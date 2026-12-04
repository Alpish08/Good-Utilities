package com.tools.app.scan

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URL
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.Executor
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * A network scanner speaking eSCL (Apple's AirScan, Mopria Scan): plain HTTP with XML, found through Bonjour as
 * `_uscan._tcp`. [base] is e.g. `http://192.168.1.20:80/eSCL`. [wsd]: Microsoft's WSD Scan instead (older Brother, Epson,
 * Canon…), and [base] is the device's scanner service, e.g. `http://192.168.1.181:80/WebServices/ScannerService`.
 */
data class Scanner(val key: String, val base: String, val name: String, val model: String, val wsd: Boolean = false) {
    val host: String get() = runCatching { URL(base).host.trim('[', ']') }.getOrDefault(base)
    val title: String get() = model.ifBlank { name.ifBlank { host } }
}

enum class Source(val escl: String) { Glass("Platen"), Feeder("Feeder") }

/** What one input (glass or feeder) can do. Sizes are in 1/300 inch (eSCL's unit; WSD's 1/1000 are converted). */
data class SourceCaps(val colorModes: List<String>, val resolutions: List<Int>, val maxW: Int, val maxH: Int)

data class ScannerCaps(val model: String, val sources: Map<Source, SourceCaps>, val jpeg: Boolean)

class ScanException(message: String, val code: Int = 0) : Exception(message)

/** eSCL over HTTP: capabilities, then a scan job whose pages are fetched one by one. */
object Escl {
    private val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    })
    private val sslFactory by lazy { SSLContext.getInstance("TLS").apply { init(null, trustAll, SecureRandom()) }.socketFactory }
    private val anyHost = HostnameVerifier { _, _ -> true }

    /** Wi-Fi first: on a Wi-Fi without internet Android may otherwise send LAN traffic over mobile data. */
    fun lanNetwork(context: Context): Network? = try {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        @Suppress("DEPRECATION")
        cm.allNetworks.firstOrNull {
            val c = cm.getNetworkCapabilities(it)
            c != null && (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        }
    } catch (_: Exception) { null }

    class Response(val code: Int, val location: String?, val body: ByteArray, val contentType: String? = null)

    fun http(context: Context, method: String, url: String, body: String? = null, readTimeout: Int = 30_000, contentType: String = "text/xml"): Response {
        val u = URL(url)
        val conn = (lanNetwork(context)?.openConnection(u) ?: u.openConnection()) as HttpURLConnection
        if (conn is HttpsURLConnection) { conn.sslSocketFactory = sslFactory; conn.hostnameVerifier = anyHost }
        conn.requestMethod = method
        conn.connectTimeout = 6000
        conn.readTimeout = readTimeout
        conn.useCaches = false
        conn.instanceFollowRedirects = false
        conn.setRequestProperty("User-Agent", "GoodUtilities-Scan/1.0")
        try {
            if (body != null) {
                val bytes = body.toByteArray()
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", contentType)
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { it.write(bytes) }
            }
            val code = conn.responseCode
            val data = runCatching { (if (code < 400) conn.inputStream else conn.errorStream)?.use { it.readBytes() } }.getOrNull() ?: ByteArray(0)
            return Response(code, conn.getHeaderField("Location"), data, conn.contentType)
        } finally { conn.disconnect() }
    }

    fun capabilities(context: Context, s: Scanner): ScannerCaps {
        val r = http(context, "GET", "${s.base}/ScannerCapabilities", readTimeout = 10_000)
        if (r.code != 200) throw ScanException("HTTP ${r.code}", r.code)
        return parseCaps(String(r.body))
    }

    fun section(xml: String, tag: String): String? =
        Regex("<(?:\\w+:)?$tag(?:\\s[^>]*)?>(.*?)</(?:\\w+:)?$tag>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)

    fun values(xml: String, tag: String): List<String> =
        Regex("<(?:\\w+:)?$tag(?:\\s[^>]*)?>([^<]*)<").findAll(xml).map { it.groupValues[1].trim() }.toList()

    fun parseCaps(xml: String): ScannerCaps {
        fun caps(block: String): SourceCaps {
            val discrete = section(block, "DiscreteResolutions")?.let { values(it, "XResolution").mapNotNull { v -> v.toIntOrNull() } }.orEmpty()
            val range = section(block, "XResolutionRange")?.let { r ->
                val min = values(r, "Min").firstOrNull()?.toIntOrNull() ?: 75
                val max = values(r, "Max").firstOrNull()?.toIntOrNull() ?: 600
                listOf(75, 100, 150, 200, 300, 400, 600, 1200).filter { it in min..max }
            }.orEmpty()
            return SourceCaps(
                colorModes = values(block, "ColorMode").distinct(),
                resolutions = (discrete + range).distinct().sorted(),
                maxW = values(block, "MaxWidth").firstOrNull()?.toIntOrNull() ?: 2550,
                maxH = values(block, "MaxHeight").firstOrNull()?.toIntOrNull() ?: 3508,
            )
        }
        val sources = buildMap {
            section(xml, "Platen")?.let { put(Source.Glass, caps(it)) }
            section(xml, "Adf")?.let { adf -> put(Source.Feeder, caps(section(adf, "AdfSimplexInputCaps") ?: adf)) }
        }
        val formats = values(xml, "DocumentFormatExt") + values(xml, "DocumentFormat")
        return ScannerCaps(
            model = values(xml, "MakeAndModel").firstOrNull().orEmpty(),
            sources = sources,
            jpeg = formats.isEmpty() || formats.any { it.contains("jpeg", true) },
        )
    }

    /** A4 outside North America, Letter in it, cut down to what the input can take. In 1/300 inch. */
    fun paper(caps: SourceCaps, source: Source): Pair<Int, Int> {
        if (source == Source.Glass) return caps.maxW to caps.maxH // the whole glass, like Windows Scan
        val letter = java.util.Locale.getDefault().country in setOf("US", "CA", "MX", "PH")
        val (w, h) = if (letter) 2550 to 3300 else 2480 to 3508
        return w.coerceAtMost(caps.maxW) to h.coerceAtMost(caps.maxH)
    }

    fun jobXml(source: Source, colorMode: String, dpi: Int, w: Int, h: Int) = """<?xml version="1.0" encoding="UTF-8"?>
<scan:ScanSettings xmlns:scan="http://schemas.hp.com/imaging/escl/2011/05/03" xmlns:pwg="http://www.pwg.org/schemas/2010/12/sm">
  <pwg:Version>2.0</pwg:Version>
  <pwg:ScanRegions>
    <pwg:ScanRegion>
      <pwg:ContentRegionUnits>escl:ThreeHundredthsOfInches</pwg:ContentRegionUnits>
      <pwg:XOffset>0</pwg:XOffset>
      <pwg:YOffset>0</pwg:YOffset>
      <pwg:Width>$w</pwg:Width>
      <pwg:Height>$h</pwg:Height>
    </pwg:ScanRegion>
  </pwg:ScanRegions>
  <pwg:InputSource>${source.escl}</pwg:InputSource>
  <scan:ColorMode>$colorMode</scan:ColorMode>
  <scan:XResolution>$dpi</scan:XResolution>
  <scan:YResolution>$dpi</scan:YResolution>
  <pwg:DocumentFormat>image/jpeg</pwg:DocumentFormat>
  <scan:DocumentFormatExt>image/jpeg</scan:DocumentFormatExt>
</scan:ScanSettings>"""

    /** Starts a job and returns its URL (the Location header, made absolute). */
    fun startJob(context: Context, s: Scanner, xml: String): String {
        val r = http(context, "POST", "${s.base}/ScanJobs", xml)
        if (r.code != 201 && r.code != 200) throw ScanException("HTTP ${r.code}", r.code)
        val loc = r.location ?: throw ScanException("No job")
        return URL(URL(s.base + "/"), loc).toString().trimEnd('/')
    }

    /** One page: its JPEG, null once there are no more (404), or "not ready yet" as [ScanException] code 503. */
    fun nextPage(context: Context, job: String): ByteArray? {
        val r = http(context, "GET", "$job/NextDocument", readTimeout = 120_000)
        return when (r.code) {
            200 -> r.body.takeIf { it.isNotEmpty() }
            404 -> null
            else -> throw ScanException("HTTP ${r.code}", r.code)
        }
    }

    fun cancel(context: Context, job: String) { runCatching { http(context, "DELETE", job, readTimeout = 5000) } }

    /** The scanner at [host] typed in by hand: tries the usual eSCL addresses. */
    fun probe(context: Context, host: String): Pair<Scanner, ScannerCaps>? {
        val h = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        if (h.isEmpty()) return null
        val hostPart = if (h.contains(':') && !h.contains('.') && !h.startsWith("[")) "[$h]" else h
        val bases = if (Regex(":\\d+$").containsMatchIn(hostPart)) listOf("http://$hostPart/eSCL", "https://$hostPart/eSCL")
        else listOf("http://$hostPart/eSCL", "https://$hostPart:443/eSCL")
        for (b in bases) {
            val s = Scanner(h, b, "", "")
            val caps = runCatching { capabilities(context, s) }.getOrNull() ?: continue
            if (caps.sources.isEmpty()) continue
            return s.copy(model = caps.model) to caps
        }
        // No eSCL there: try WSD Scan (what Windows uses).
        val w = Wsd.probeHost(context, h) ?: return null
        val caps = runCatching { Wsd.capabilities(context, w) }.getOrNull() ?: return null
        return w to caps
    }

    /** Capabilities over whichever protocol [s] speaks. */
    fun capabilitiesAny(context: Context, s: Scanner): ScannerCaps = if (s.wsd) Wsd.capabilities(context, s) else capabilities(context, s)
}

/** Bonjour discovery of eSCL scanners. Holds a multicast lock only while looking. */
object ScannerDiscovery {
    private val main = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { main.post(it) }
    private val _found = MutableStateFlow<List<Scanner>>(emptyList())
    val found: StateFlow<List<Scanner>> = _found
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private var nsd: NsdManager? = null
    private var lock: WifiManager.MulticastLock? = null
    private val listeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val stopper = Runnable { stop() }
    private val queue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private val services = mutableMapOf<String, Pair<Scanner, Boolean>>() // name|type -> scanner, tls
    private val wsd = mutableMapOf<String, Scanner>() // endpoint -> scanner

    /** [keep]: search again without dropping the scanners already listed (the scanners popup re-opening). */
    @Synchronized
    fun start(context: Context, keep: Boolean = false) {
        if (_scanning.value) { main.removeCallbacks(stopper); main.postDelayed(stopper, SCAN_MS); return }
        val app = context.applicationContext
        val mgr = app.getSystemService(Context.NSD_SERVICE) as NsdManager
        nsd = mgr
        try {
            val wifi = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
            lock = wifi.createMulticastLock("good-utilities-scan").apply { setReferenceCounted(false); acquire() }
        } catch (_: Exception) {}
        queue.clear(); resolving = false
        if (!keep) { services.clear(); wsd.clear(); _found.value = emptyList() }
        _scanning.value = true
        for (type in listOf("_uscan._tcp", "_uscans._tcp")) {
            val l = object : NsdManager.DiscoveryListener {
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                override fun onDiscoveryStarted(serviceType: String?) {}
                override fun onDiscoveryStopped(serviceType: String?) {}
                override fun onServiceFound(info: NsdServiceInfo) { resolve(info) }
                override fun onServiceLost(info: NsdServiceInfo) {}
            }
            try { mgr.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, l); listeners += l } catch (_: Exception) {}
        }
        main.postDelayed(stopper, SCAN_MS)
        // WSD scanners don't use Bonjour: ask with WS-Discovery too (twice, a few seconds apart, as UDP may drop).
        Thread {
            repeat(2) { round ->
                if (!_scanning.value) return@Thread
                val matches = runCatching { Wsd.probe(app) }.getOrDefault(emptyList())
                for (m in matches) {
                    if (synchronized(this) { wsd.containsKey(m.epr) }) continue
                    val sc = runCatching { Wsd.resolve(app, m) }.getOrNull() ?: continue
                    synchronized(this) { wsd[m.epr] = sc }
                    publish()
                }
                if (round == 0) Thread.sleep(4000)
            }
        }.start()
    }

    @Synchronized
    fun stop() {
        main.removeCallbacks(stopper)
        val mgr = nsd
        if (mgr != null) for (l in listeners) try { mgr.stopServiceDiscovery(l) } catch (_: Exception) {}
        listeners.clear()
        try { lock?.takeIf { it.isHeld }?.release() } catch (_: Exception) {}
        lock = null
        queue.clear(); resolving = false
        _scanning.value = false
    }

    private fun resolve(info: NsdServiceInfo) {
        val mgr = nsd ?: return
        if (Build.VERSION.SDK_INT >= 34) {
            val cb = object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {}
                override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                    if (accept(serviceInfo)) try { mgr.unregisterServiceInfoCallback(this) } catch (_: Exception) {}
                }
                override fun onServiceLost() {}
                override fun onServiceInfoCallbackUnregistered() {}
            }
            try { mgr.registerServiceInfoCallback(info, mainExecutor, cb) } catch (_: Exception) {}
        } else {
            synchronized(this) { queue.addLast(info) }
            pump()
        }
    }

    @SuppressLint("NewApi")
    @Suppress("DEPRECATION")
    private fun pump() {
        val mgr = nsd ?: return
        val next = synchronized(this) {
            if (resolving) return
            val n = queue.removeFirstOrNull() ?: return
            resolving = true
            n
        }
        val done = Runnable { synchronized(this) { resolving = false }; pump() }
        val guard = Runnable { done.run() }
        main.postDelayed(guard, 6000)
        try {
            mgr.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) { main.removeCallbacks(guard); done.run() }
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) { accept(serviceInfo); main.removeCallbacks(guard); done.run() }
            })
        } catch (_: Exception) { main.removeCallbacks(guard); done.run() }
    }

    @SuppressLint("NewApi")
    @Suppress("DEPRECATION")
    private fun accept(info: NsdServiceInfo): Boolean {
        val addrs: List<InetAddress> = if (Build.VERSION.SDK_INT >= 34) info.hostAddresses else listOfNotNull(info.host)
        val addr = addrs.firstOrNull { it is Inet4Address }
            ?: addrs.firstOrNull { it is Inet6Address && !it.isLinkLocalAddress }
            ?: return false
        val attrs = info.attributes.mapValues { (_, v) -> v?.toString(Charsets.UTF_8).orEmpty() }
        val tls = info.serviceType.orEmpty().contains("_uscans")
        val host = (addr.hostAddress ?: return false).substringBefore('%').let { if (addr is Inet6Address) "[$it]" else it }
        val rs = (attrs["rs"] ?: "eSCL").trim('/')
        val port = info.port.takeIf { it > 0 } ?: if (tls) 443 else 80
        val uuid = attrs["UUID"]?.takeIf { it.isNotBlank() }?.lowercase()
        val scanner = Scanner(
            key = uuid ?: host,
            base = "${if (tls) "https" else "http"}://$host:$port" + (if (rs.isEmpty()) "" else "/$rs"),
            name = info.serviceName.orEmpty().replace("\\032", " "),
            model = attrs["ty"].orEmpty(),
        )
        synchronized(this) { services[info.serviceName + "|" + tls] = scanner to tls }
        publish()
        return true
    }

    private fun publish() {
        val (escl, ws) = synchronized(this) { services.values.toList() to wsd.values.toList() }
        val bonjour = escl.groupBy { it.first.key }.map { (_, g) -> (g.firstOrNull { !it.second } ?: g.first()).first }
        // A printer with both protocols is listed once, with eSCL (simpler and usually faster).
        _found.value = (bonjour + ws.filter { w -> bonjour.none { it.host == w.host } }).sortedBy { it.title.lowercase() }
    }

    private const val SCAN_MS = 12_000L // Bonjour answers in a second or two; WSD probes twice over ~7 s
}
