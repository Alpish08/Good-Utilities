package com.tools.app.applock

import com.tools.app.ui.t
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import com.tools.app.R

/**
 * The lock card shown behind Samsung's biometric sheet: an opaque, very dark gradient tinted with
 * the app's icon colour (from the top), with the icon, name and "Locked" in the upper third (clear of the sheet).
 * The instant cover and LockActivity build the same card, so the hand-off between them is invisible.
 */
object LockCard {
    const val FADE_IN_MS = 150L
    /** Fade-in when the cover starts at the tap on a Home screen icon (over the launcher's opening animation). */
    const val TAP_FADE_IN_MS = 220L
    const val FADE_OUT_MS = 170L

    private val tints = HashMap<String, Int>()

    /**
     * Centre of Samsung's sheet button ("Use PIN") above the screen's bottom edge. Its card is
     * anchored to the bottom, so the button stays put whatever the title; measured on One UI 8.5.
     */
    private const val SHEET_BUTTON_DP = 303f
    /** The same in landscape, where Samsung's sheet is a small card at the bottom centre (measured on One UI 8.5). */
    private const val SHEET_BUTTON_LANDSCAPE_DP = 41f

    private fun landscape(context: Context) =
        context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    /**
     * In landscape, whether the in-display fingerprint sensor (at the bottom of the screen in portrait) is on the right:
     * turned to ROTATION_90 the phone's top is on the left, so its bottom (and the sensor) is on the right.
     */
    fun sensorOnRight(context: Context): Boolean {
        val rotation = runCatching {
            @Suppress("DEPRECATION")
            context.getSystemService(android.view.WindowManager::class.java).defaultDisplay.rotation
        }.getOrDefault(android.view.Surface.ROTATION_90)
        return rotation != android.view.Surface.ROTATION_270
    }

    /**
     * While the cover hides Samsung's sheet: "Use PIN" drawn right over Samsung's own (now hidden)
     * button, so a tap there still reaches it, plus a line for "not recognised". Returns that line.
     */
    fun addPromptHints(root: FrameLayout): TextView {
        val context = root.context
        val dp = context.resources.displayMetrics.density
        val sec = Typeface.create("sec", Typeface.NORMAL)
        val button = TextView(context).apply {
            text = t(R.string.lock_use_pin)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(sec, 600, false)
            gravity = Gravity.CENTER
        }
        root.addView(button, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, (26 * dp).toInt()).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = (((if (landscape(context)) SHEET_BUTTON_LANDSCAPE_DP else SHEET_BUTTON_DP) - 13) * dp).toInt()
        })
        val status = TextView(context).apply {
            setTextColor(Color.argb(170, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(sec, 500, false)
            gravity = Gravity.CENTER
        }
        root.addView(status, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM
            bottomMargin = (((if (landscape(context)) SHEET_BUTTON_LANDSCAPE_DP else SHEET_BUTTON_DP) + 40) * dp).toInt()
        })
        return status
    }

    /** Dark tint derived from the app icon (cached; ~1 ms the first time). */
    private fun tint(context: Context, pkg: String): Int = tints.getOrPut(pkg) {
        runCatching {
            val bmp = context.packageManager.getApplicationIcon(pkg).toBitmap(64, 64)
            val p = Palette.from(bmp).generate()
            val base = (p.vibrantSwatch ?: p.dominantSwatch)?.rgb ?: Color.DKGRAY
            ColorUtils.blendARGB(base, Color.BLACK, 0.78f)
        }.getOrDefault(Color.rgb(24, 24, 24))
    }

    private const val COLUMN = "lockColumn"

    /**
     * How far up the icon moves in landscape while the PIN pad is open: half the height of what goes under it (the
     * 14 dp gap, "Enter your PIN", 12 dp and the dots, about 60 dp), so icon, name, PIN line and dots are centred
     * together.
     */
    const val ASIDE_LIFT_DP = 30f

    /**
     * Landscape only: slides the card's icon, name and "Locked" into the half away from the fingerprint sensor (and up a
     * little) while the PIN pad is open, or back to the middle. Returns the column's bottom edge after the move (px).
     */
    fun moveAside(card: View, aside: Boolean, animate: Boolean): Float? {
        val column = card.findViewWithTag<View>(COLUMN) ?: return null
        val context = card.context
        val dp = context.resources.displayMetrics.density
        val quarter = context.resources.displayMetrics.widthPixels / 4f
        val x = if (!aside) 0f else if (sensorOnRight(context)) -quarter else quarter
        val y = if (aside) -ASIDE_LIFT_DP * dp else 0f
        if (animate) column.animate().translationX(x).translationY(y).setDuration(300)
            .setInterpolator(android.view.animation.PathInterpolator(0.22f, 0.25f, 0f, 1f)).start()
        else { column.translationX = x; column.translationY = y }
        return column.bottom + y
    }

    fun build(context: Context, pkg: String): View {
        val pm = context.packageManager
        val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
        val dp = context.resources.displayMetrics.density
        val screenH = context.resources.displayMetrics.heightPixels
        val sec = Typeface.create("sec", Typeface.NORMAL)

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        column.addView(ImageView(context).apply {
            info?.let { setImageDrawable(pm.getApplicationIcon(it)) }
        }, LinearLayout.LayoutParams((80 * dp).toInt(), (80 * dp).toInt()))
        column.addView(TextView(context).apply {
            text = info?.let { pm.getApplicationLabel(it) } ?: ""
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.create(sec, 700, false)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = (20 * dp).toInt()
        })
        column.addView(TextView(context).apply {
            text = t(R.string.lock_locked_2)
            setTextColor(Color.argb(170, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(sec, 500, false)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_lock_small, 0, 0, 0)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(Color.argb(170, 255, 255, 255))
            compoundDrawablePadding = (6 * dp).toInt()
            gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = (6 * dp).toInt()
        })

        val tint = tint(context, pkg)
        return FrameLayout(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, // colour at the top, black at the bottom
                intArrayOf(tint, ColorUtils.blendARGB(tint, Color.BLACK, 0.55f), Color.BLACK),
            )
            if (landscape(context)) {
                // Landscape: the icon, name and "Locked" centred on the screen (well clear of "Use PIN" at the bottom).
                // When the PIN pad opens they move into the half away from the fingerprint sensor ([moveAside]).
                val half = context.resources.displayMetrics.widthPixels / 2
                addView(column, FrameLayout.LayoutParams(half, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER
                })
                column.tag = COLUMN
            } else addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.TOP
                topMargin = (screenH * 0.2f).toInt()
            })
        }
    }
}
