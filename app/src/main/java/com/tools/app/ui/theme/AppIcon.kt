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
    private fun component(c: Context, s: GlowStyle) = ComponentName(c.packageName, "com.tools.app.icon.${s.name}")

    fun apply(c: Context, style: GlowStyle) {
        val pm = c.packageManager
        val wanted = component(c, style)
        // Turn the new one on first, so there's never a moment without a launcher entry.
        if (pm.getComponentEnabledSetting(wanted) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
            pm.setComponentEnabledSetting(wanted, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        GlowStyle.entries.filter { it != style }.forEach { s ->
            val other = component(c, s)
            if (pm.getComponentEnabledSetting(other) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
                pm.setComponentEnabledSetting(other, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
