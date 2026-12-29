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

    /** How strongly the locked app behind the card is blurred (dp), when the phone allows blurring other windows. */
    private const val BLUR_DP = 42f

    /**
     * Samsung's own blur (SemBlurInfo, what One UI's panels use): blurs what's behind the window under a view. Samsung
     * turns Android's cross-window blur off, so on Galaxy phones this is the only way.
     */
    private val semBlur: Boolean by lazy {
        runCatching {
            val info = Class.forName("android.view.SemBlurInfo")
            info.getField("BLUR_MODE_WINDOW")
            View::class.java.getMethod("semSetBlurInfo", info)
        }.isSuccess
    }

    /** Android's own blur behind the window (FLAG_BLUR_BEHIND), where there's no Samsung blur. */
    fun windowBlur(context: Context): Boolean =
        !semBlur && android.os.Build.VERSION.SDK_INT >= 31 &&
            context.getSystemService(android.view.WindowManager::class.java)?.isCrossWindowBlurEnabled == true

    /** Live blur behind the card, one way or the other. */
    fun blurs(context: Context): Boolean = semBlur || windowBlur(context)

    /** Samsung blur of what's behind the window, under [view], at [radius] px (0 turns it off). */
    fun setSemBlur(view: View, radius: Int): Boolean = semBlur && runCatching {
        val info = Class.forName("android.view.SemBlurInfo")
        val builderClass = Class.forName("android.view.SemBlurInfo\$Builder")
        val built = if (radius <= 0) null else {
            val mode = info.getField("BLUR_MODE_WINDOW").getInt(null)
            val b = builderClass.getConstructor(Int::class.javaPrimitiveType).newInstance(mode)
            builderClass.getMethod("setRadius", Int::class.javaPrimitiveType).invoke(b, radius)
            builderClass.getMethod("setBackgroundColor", Int::class.javaPrimitiveType).invoke(b, Color.TRANSPARENT)
            builderClass.getMethod("build").invoke(b)
        }
        View::class.java.getMethod("semSetBlurInfo", info).invoke(view, built)
    }.onFailure { android.util.Log.w("LockCard", "Samsung blur failed", it) }.isSuccess

    fun blurRadius(context: Context): Int = (BLUR_DP * context.resources.displayMetrics.density).toInt()

    /**
     * Runs [apply] with the blur radius going from [from] to [to] (fractions of the full blur) over [ms], in step with a
     * view fading in or out (a view's alpha doesn't touch the window's blur).
     */
    fun animateBlur(context: Context, from: Float, to: Float, ms: Long, apply: (Int) -> Unit): android.animation.ValueAnimator {
        val full = blurRadius(context)
        return android.animation.ValueAnimator.ofFloat(from, to).apply {
            duration = ms
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { apply((full * (it.animatedValue as Float)).toInt()) }
            start()
        }
    }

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
    private const val SOLID = "lockSolid"
    /** The cover's tint, icon and name fade in this much slower than its blur. */
    private const val CONTENT_FADE = 1.8f

    /**
     * The cover's fade-in: the card (and its blur) over [ms] from [from]; the tint, icon and name over it more
     * gradually, so the blurred app shows clearly first.
     */
    fun fadeIn(card: View, from: Float, ms: Long) {
        val interp = android.view.animation.DecelerateInterpolator()
        card.alpha = from
        card.animate().alpha(1f).setDuration(ms).setInterpolator(interp).start()
        val slow = (ms * CONTENT_FADE).toLong()
        // Every layer but the solid one (which waits at 0 for [toSolid]): the tint and the icon/name column.
        val group = card as? android.view.ViewGroup ?: return
        for (i in 0 until group.childCount) group.getChildAt(i).takeIf { it.tag != SOLID }?.let { v ->
            v.alpha = from
            v.animate().alpha(1f).setDuration(slow).setInterpolator(interp).start()
        }
    }
    const val TO_SOLID_MS = 180L

    /**
     * The blurred cover turns into the solid card (before Samsung's sheet opens under it, which would show through the
     * blur). [onSolid] runs once it's opaque, to switch the blur off. False when the card has no blur to fade from.
     */
    fun toSolid(card: View, animate: Boolean, onSolid: () -> Unit): Boolean {
        val solid = card.findViewWithTag<View>(SOLID) ?: return false
        if (!animate) { solid.animate().cancel(); solid.alpha = 1f; onSolid(); return true }
        solid.animate().alpha(1f).setDuration(TO_SOLID_MS).setInterpolator(android.view.animation.DecelerateInterpolator())
            .withEndAction(onSolid).start()
        return true
    }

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

    fun build(context: Context, pkg: String, blurred: Boolean = blurs(context)): View {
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

        // Black background (App lock settings): no colour from the app's icon, so the fades are all black.
        val tint = if (PinStore.black(context)) Color.BLACK else tint(context, pkg)
        return FrameLayout(context).apply {
            // Samsung's blur draws in place of this view's own background, so the colours go on a layer above it.
            val shade = if (blurred && semBlur) View(context).also { addView(it, FrameLayout.LayoutParams(-1, -1)) } else this
            if (blurred && semBlur) setSemBlur(this, blurRadius(context))
            // Blurred: the solid card waits on top of the see-through colours, hidden until [toSolid].
            if (blurred) addView(View(context).apply {
                tag = SOLID
                alpha = 0f
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(tint, ColorUtils.blendARGB(tint, Color.BLACK, 0.55f), Color.BLACK),
                ).apply { setDither(true) }
            }, FrameLayout.LayoutParams(-1, -1))
            shade.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, // colour at the top, black at the bottom
                // Blurred: the same colours, see-through, so the blurred app shows under them (dimmed most at the
                // bottom, under Samsung's sheet).
                if (blurred) intArrayOf(
                    ColorUtils.setAlphaComponent(tint, 95),
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(tint, Color.BLACK, 0.55f), 115),
                    Color.argb(145, 0, 0, 0),
                ) else intArrayOf(tint, ColorUtils.blendARGB(tint, Color.BLACK, 0.55f), Color.BLACK),
            ).apply {
                // Dark gradients over a tall screen band into visible steps (~30 shades per half); dithering mixes them.
                setDither(true)
            }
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
