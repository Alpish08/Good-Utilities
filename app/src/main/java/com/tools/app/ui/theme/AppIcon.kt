package com.tools.app.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The Home screen icon follows the Home background colour: each [GlowStyle] has its own launcher entry (an activity
 * alias in the manifest, `.icon.<Style>`) with the icon in that colour, and only the matching one is enabled.
 * One UI Home swaps the icon (it may move to the end of the Apps screen or the next free Home screen spot).
 */
object AppIcon {
    /**
     * One UI shows the flat pictures as they are (matching an icon pack's tiles). Other launchers shrink a flat picture
     * onto a white circle, so they get the adaptive twins (`.icon.<Style>Adaptive`).
     */
    private val oneUi = android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    private fun name(s: GlowStyle, adaptive: Boolean) = "com.tools.app.icon.${s.name}" + if (adaptive) "Adaptive" else ""

    fun apply(c: Context, style: GlowStyle) {
        val pm = c.packageManager
        val state = { n: String -> pm.getComponentEnabledSetting(ComponentName(c.packageName, n)) }
        val wanted = if (!oneUi) {
            // AMOLED has no twin: it's Midnight's icon.
            name(if (style == GlowStyle.Amoled) GlowStyle.Midnight else style, adaptive = true)
        } else {
            // Midnight and the old AMOLED palette share an icon: someone moved from AMOLED keeps its launcher entry (a
            // swap would move the icon and close the app for nothing).
            val keep = if (style == GlowStyle.Midnight && state(name(GlowStyle.Amoled, false)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
                GlowStyle.Amoled else style
            name(keep, adaptive = false)
        }
        // Turn the new one on first, so there's never a moment without a launcher entry.
        if (state(wanted) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
            pm.setComponentEnabledSetting(ComponentName(c.packageName, wanted), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        val all = GlowStyle.entries.map { name(it, false) } + GlowStyle.entries.filter { it != GlowStyle.Amoled }.map { name(it, true) }
        all.filter { it != wanted }.forEach { n ->
            if (state(n) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
                pm.setComponentEnabledSetting(ComponentName(c.packageName, n), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
