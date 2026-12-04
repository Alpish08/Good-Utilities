package com.tools.app.scan

import android.content.Context
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.util.UUID

/**
 * Microsoft's WSD Scan (Web Services for Devices), what Windows' Scan app uses: SOAP over HTTP, found with
 * WS-Discovery (UDP 3702). Many printers without eSCL have it (e.g. Brother's MFC-L2700 series). Sizes in its
 * messages are 1/1000 inch.
 */
object Wsd {
    private const val SCAN_NS = "http://schemas.microsoft.com/windows/2006/08/wdp/scan"
    private const val ANON = "http://schemas.xmlsoap.org/ws/2004/08/addressing/role/anonymous"

    private fun envelope(to: String, action: String, body: String) = """<?xml version="1.0" encoding="utf-8"?>
<soap:Envelope xmlns:soap="http://www.w3.org/2003/05/soap-envelope" xmlns:wsa="http://schemas.xmlsoap.org/ws/2004/08/addressing" xmlns:wsd="http://schemas.xmlsoap.org/ws/2005/04/discovery" xmlns:wscn="$SCAN_NS"><soap:Header><wsa:To>$to</wsa:To><wsa:Action>$action</wsa:Action><wsa:MessageID>urn:uuid:${UUID.randomUUID()}</wsa:MessageID><wsa:ReplyTo><wsa:Address>$ANON</wsa:Address></wsa:ReplyTo></soap:Header><soap:Body>$body</soap:Body></soap:Envelope>"""

    private fun v(xml: String, tag: String) = Escl.values(xml, tag)
    private fun sec(xml: String, tag: String) = Escl.section(xml, tag)

    /** A device that answered a probe: its endpoint (urn:uuid:…) and metadata URLs. */
    data class Match(val epr: String, val xaddrs: List<String>)

    /**
     * Sends a WS-Discovery probe for scanners, to [target] (one printer, typed in) or to everyone on the network, and
     * collects the answers for [waitMs].
     */
    fun probe(context: Context, target: InetAddress? = null, waitMs: Int = 3000): List<Match> {
        val msg = envelope(
            "urn:schemas-xmlsoap-org:ws:2005:04:discovery", "http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe",
            "<wsd:Probe><wsd:Types>wscn:ScanDeviceType</wsd:Types></wsd:Probe>",
        ).toByteArray()
        val out = linkedMapOf<String, Match>()
        DatagramSocket().use { sock ->
            runCatching { Escl.lanNetwork(context)?.bindSocket(sock) }
            sock.soTimeout = 500
            val dest = target ?: InetAddress.getByName("239.255.255.250")
            repeat(2) { sock.send(DatagramPacket(msg, msg.size, dest, 3702)) } // UDP: send twice, as the spec suggests
            val end = System.currentTimeMillis() + waitMs
            val buf = ByteArray(65535)
            while (System.currentTimeMillis() < end) {
                val p = DatagramPacket(buf, buf.size)
                try { sock.receive(p) } catch (_: SocketTimeoutException) { continue }
                val xml = String(p.data, 0, p.length)
                if (!xml.contains("ScanDeviceType")) continue
                val epr = sec(xml, "EndpointReference")?.let { v(it, "Address").firstOrNull() } ?: continue
                val xaddrs = v(xml, "XAddrs").firstOrNull()?.split(' ')?.filter { it.startsWith("http") }.orEmpty()
                if (xaddrs.isNotEmpty()) out[epr] = Match(epr, xaddrs)
            }
        }
        return out.values.toList()
    }

    /** Reads the device's metadata for its scanner service and model. Null if it has none. */
    fun resolve(context: Context, m: Match): Scanner? {
        for (x in m.xaddrs.sortedBy { if (it.contains('[')) 1 else 0 }) {
            val r = runCatching {
                Escl.http(context, "POST", x, envelope(m.epr, "http://schemas.xmlsoap.org/ws/2004/09/transfer/Get", ""), 8000, "application/soap+xml")
            }.getOrNull() ?: continue
            if (r.code != 200) continue
            val xml = String(r.body)
            val hosted = Regex("<(?:\\w+:)?Hosted>(.*?)</(?:\\w+:)?Hosted>", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { it.groupValues[1] }.toList()
            val svc = hosted.firstOrNull { it.contains("ScannerServiceType") } ?: hosted.firstOrNull { v(it, "Address").any { a -> a.contains("scan", true) } } ?: continue
            val addr = v(svc, "Address").firstOrNull { it.startsWith("http") } ?: continue
            val model = v(xml, "ModelName").firstOrNull().orEmpty()
            val friendly = v(xml, "FriendlyName").firstOrNull().orEmpty()
            val host = runCatching { URL(addr).host }.getOrDefault(addr)
            // Friendly names are often the model plus a serial ("… series [3c2af42edb3c]"): show the address instead.
            val name = friendly.takeUnless { model.isNotBlank() && it.startsWith(model) }.orEmpty()
            return Scanner(key = host, base = addr, name = name, model = model.ifBlank { friendly }, wsd = true)
        }
        return null
    }

    private class Fault(val code: Int, val subcode: String) : Exception(subcode)

    private fun call(context: Context, s: Scanner, action: String, body: String, readTimeout: Int = 30_000): Escl.Response {
        val r = Escl.http(context, "POST", s.base, envelope(s.base, "$SCAN_NS/$action", body), readTimeout, "application/soap+xml")
        if (r.code != 200) {
            val text = String(r.body)
            val sub = (sec(text, "Subcode")?.let { v(it, "Value").firstOrNull() } ?: v(text, "Value").lastOrNull()).orEmpty().substringAfter(':')
            throw Fault(r.code, sub.ifBlank { "HTTP ${r.code}" })
        }
        return r
    }

    fun capabilities(context: Context, s: Scanner): ScannerCaps {
        val r = call(
            context, s, "GetScannerElements",
            "<wscn:GetScannerElementsRequest><wscn:RequestedElements><wscn:Name>wscn:ScannerDescription</wscn:Name><wscn:Name>wscn:ScannerConfiguration</wscn:Name></wscn:RequestedElements></wscn:GetScannerElementsRequest>",
            10_000,
        )
        val xml = String(r.body)
        fun caps(block: String, res: String, color: String, max: String) = SourceCaps(
            colorModes = sec(block, color)?.let { v(it, "ColorEntry") }.orEmpty().distinct(),
            resolutions = sec(block, res)?.let { sec(it, "Widths") }?.let { v(it, "Width").mapNotNull { w -> w.toIntOrNull() } }.orEmpty().distinct().sorted(),
            maxW = sec(block, max)?.let { v(it, "Width").firstOrNull()?.toIntOrNull() }?.let { it * 3 / 10 } ?: 2550,
            maxH = sec(block, max)?.let { v(it, "Height").firstOrNull()?.toIntOrNull() }?.let { it * 3 / 10 } ?: 3508,
        )
        val sources = buildMap {
            sec(xml, "Platen")?.let { put(Source.Glass, caps(it, "PlatenResolutions", "PlatenColor", "PlatenMaximumSize")) }
            sec(xml, "ADF")?.let { adf -> put(Source.Feeder, caps(sec(adf, "ADFFront") ?: adf, "ADFResolutions", "ADFColor", "ADFMaximumSize")) }
        }
        val formats = v(xml, "FormatValue")
        return ScannerCaps(
            model = sec(xml, "ScannerDescription")?.let { v(it, "ScannerName").firstOrNull() }.orEmpty(),
            sources = sources,
            jpeg = formats.isEmpty() || formats.any { it == "exif" || it == "jfif" },
        )
    }

    /** A running job: what RetrieveImage and CancelJob need. */
    class JobHandle(val id: String, val token: String)

    fun startJob(context: Context, s: Scanner, caps: ScannerCaps, source: Source, colorMode: String, dpi: Int, w300: Int, h300: Int): JobHandle {
        val w = w300 * 10 / 3; val h = h300 * 10 / 3
        val format = if (caps.jpeg) "exif" else "jfif"
        val ticket = """<wscn:ScanTicket><wscn:JobDescription><wscn:JobName>Scan</wscn:JobName><wscn:JobOriginatingUserName>Good Utilities</wscn:JobOriginatingUserName></wscn:JobDescription><wscn:DocumentParameters><wscn:Format>$format</wscn:Format><wscn:ImagesToTransfer>${if (source == Source.Glass) 1 else 0}</wscn:ImagesToTransfer><wscn:InputSource>${if (source == Source.Glass) "Platen" else "ADF"}</wscn:InputSource><wscn:InputSize><wscn:InputMediaSize><wscn:Width>$w</wscn:Width><wscn:Height>$h</wscn:Height></wscn:InputMediaSize></wscn:InputSize><wscn:MediaSides><wscn:MediaFront><wscn:ScanRegion><wscn:ScanRegionXOffset>0</wscn:ScanRegionXOffset><wscn:ScanRegionYOffset>0</wscn:ScanRegionYOffset><wscn:ScanRegionWidth>$w</wscn:ScanRegionWidth><wscn:ScanRegionHeight>$h</wscn:ScanRegionHeight></wscn:ScanRegion><wscn:ColorProcessing>$colorMode</wscn:ColorProcessing><wscn:Resolution><wscn:Width>$dpi</wscn:Width><wscn:Height>$dpi</wscn:Height></wscn:Resolution></wscn:MediaFront></wscn:MediaSides></wscn:DocumentParameters></wscn:ScanTicket>"""
        val r = try { call(context, s, "CreateScanJob", "<wscn:CreateScanJobRequest>$ticket</wscn:CreateScanJobRequest>") }
        catch (f: Fault) { throw ScanException(f.subcode, if (f.subcode.contains("Busy", true)) 503 else if (f.subcode.contains("NoImages", true) || f.subcode.contains("Empty", true)) 409 else f.code) }
        val xml = String(r.body)
        val id = v(xml, "JobId").firstOrNull() ?: throw ScanException("No job")
        return JobHandle(id, v(xml, "JobToken").firstOrNull().orEmpty())
    }

    /** The next page's image, or null when there are no more. */
    fun nextPage(context: Context, s: Scanner, job: JobHandle, page: Int): ByteArray? {
        val r = try {
            call(
                context, s, "RetrieveImage",
                "<wscn:RetrieveImageRequest><wscn:JobId>${job.id}</wscn:JobId><wscn:JobToken>${job.token}</wscn:JobToken><wscn:DocumentDescription><wscn:DocumentName>page$page</wscn:DocumentName></wscn:DocumentDescription></wscn:RetrieveImageRequest>",
                120_000,
            )
        } catch (f: Fault) {
            if (f.subcode.contains("NoImagesAvailable", true) || f.subcode.contains("JobIdNotFound", true) || f.subcode.contains("InvalidJob", true)) return null
            throw ScanException(f.subcode, if (f.subcode.contains("Busy", true)) 503 else f.code)
        }
        return image(r.body, r.contentType)
    }

    /** The image part of an MTOM (multipart/related) reply. */
    private fun image(body: ByteArray, contentType: String?): ByteArray? {
        val boundary = contentType?.let { Regex("boundary=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
        if (boundary != null) {
            val delim = "--$boundary".toByteArray()
            var at = indexOf(body, delim, 0)
            while (at >= 0) {
                val headStart = at + delim.size
                val headEnd = indexOf(body, "\r\n\r\n".toByteArray(), headStart).takeIf { it >= 0 } ?: break
                val next = indexOf(body, delim, headEnd)
                val headers = String(body, headStart, headEnd - headStart)
                if (headers.contains("image/", true) || headers.contains("application/octet-stream", true)) {
                    var end = if (next < 0) body.size else next
                    if (end >= 2 && body[end - 2] == '\r'.code.toByte() && body[end - 1] == '\n'.code.toByte()) end -= 2
                    return body.copyOfRange(headEnd + 4, end)
                }
                at = next
            }
        }
        // Fallback: the JPEG's own start and end markers.
        val start = indexOf(body, byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()), 0).takeIf { it >= 0 } ?: return null
        var end = body.size - 2
        while (end > start && !(body[end] == 0xFF.toByte() && body[end + 1] == 0xD9.toByte())) end--
        return body.copyOfRange(start, end + 2)
    }

    private fun indexOf(a: ByteArray, b: ByteArray, from: Int): Int {
        outer@ for (i in from..a.size - b.size) {
            for (j in b.indices) if (a[i + j] != b[j]) continue@outer
            return i
        }
        return -1
    }

    fun cancel(context: Context, s: Scanner, job: JobHandle) {
        runCatching { call(context, s, "CancelJob", "<wscn:CancelJobRequest><wscn:JobId>${job.id}</wscn:JobId></wscn:CancelJobRequest>", 5000) }
    }

    /** The scanner at [host] typed in by hand. */
    fun probeHost(context: Context, host: String): Scanner? {
        val addr = runCatching { InetAddress.getByName(host.trim().trim('[', ']').substringBefore('/')) }.getOrNull() ?: return null
        val m = probe(context, addr, 2500).firstOrNull() ?: return null
        return resolve(context, m)
    }
}
