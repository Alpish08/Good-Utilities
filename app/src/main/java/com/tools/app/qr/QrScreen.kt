package com.tools.app.qr

import com.tools.app.R
import com.tools.app.ui.t
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OneUiScaffold
import com.tools.app.ui.PillButton
import com.tools.app.ui.RoundCard
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.description
import com.tools.app.ui.theme.OneUi
import com.tools.app.ui.theme.SamsungFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** In-app version of the "QR code" share target: type or paste a link or text, then save or share the code. */
@Composable
fun QrScreen(onBack: () -> Unit) {
    val c = OneUi.colors
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var text by rememberSaveable { mutableStateOf("") }
    val input = text.trim()

    // Re-encoded shortly after typing stops; null while empty, Result.failure when too long.
    val qr by produceState<Result<Bitmap>?>(null, input) {
        if (input.isEmpty()) { value = null; return@produceState }
        delay(150)
        value = withContext(Dispatchers.Default) { runCatching { QrCode.encode(input, 1024) } }
    }
    val bitmap = qr?.getOrNull()
    val image = remember(bitmap) { bitmap?.asImageBitmap() }

    OneUiScaffold(
        title = t(R.string.home_qr_code),
        onBack = onBack,
        expandedTitle = true,
        actions = { com.tools.app.ui.TipsMenu(listOf(com.tools.app.ui.Tip(t(R.string.qr_share_to_qr_code), t(R.string.qr_share_a_link_or_text_from_any_app_and)))) },
        // Like the downloaders: always there, greyed until there's a code, and above the keyboard while typing.
        bottomBar = {
            Row(Modifier.imePadding(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(t(R.string.dns_save), tonal = true, enabled = bitmap != null, modifier = Modifier.weight(1f), onClick = {
                    val b = bitmap ?: return@PillButton
                    val r = runCatching { com.tools.app.ui.Images.saveJpeg(context, QrCode.padded(b), "qr_${System.currentTimeMillis()}") }
                    Toast.makeText(context, if (r.isSuccess) t(R.string.video_saved_to, com.tools.app.ui.Images.FOLDER) else r.exceptionOrNull()?.message ?: t(R.string.qr_couldn_t_save), Toast.LENGTH_SHORT).show()
                })
                PillButton(t(R.string.video_share), icon = OneUiIcons.Share, enabled = bitmap != null, modifier = Modifier.weight(1f), onClick = { bitmap?.let { QrCode.share(context, QrCode.padded(it)) } })
            }
        },
    ) {
        item(key = "input") {
            RoundCard {
                // The downloaders' link card: just the box (its hint says what goes in), with Paste / Clear.
                Column(Modifier.padding(start = 20.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it },
                            textStyle = TextStyle(fontFamily = SamsungFont, fontSize = 16.sp, color = c.text),
                            cursorBrush = SolidColor(c.accent),
                            maxLines = 6,
                            modifier = Modifier.weight(1f).heightIn(min = 24.dp).padding(vertical = 12.dp),
                            decorationBox = { inner ->
                                Box {
                                    if (text.isEmpty()) Text(t(R.string.qr_type_or_paste_anything), fontSize = 16.sp, color = c.textSecondary.copy(alpha = 0.7f))
                                    inner()
                                }
                            },
                        )
                        if (text.isNotEmpty()) ToolbarIcon(OneUiIcons.Close, t(R.string.about_clear)) { text = "" }
                        else ToolbarIcon(OneUiIcons.ContentPaste, t(R.string.music_paste)) {
                            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                            val t = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                            if (!t.isNullOrBlank()) { focus.clearFocus(); text = t.trim() }
                        }
                    }
                }
            }
        }
        item(key = "qr") {
            AnimatedVisibility(
                visible = image != null,
                enter = fadeIn(tween(220)) + scaleIn(tween(320, easing = com.tools.app.ui.theme.OneUiEasing), initialScale = 0.92f),
                exit = fadeOut(tween(150)),
            ) {
                // Just the code on its white tile, straight on the page.
                // In landscape it's sized to fit between the text field and the buttons, not to the width (half off screen).
                val cfg = androidx.compose.ui.platform.LocalConfiguration.current
                val side = minOf(cfg.screenWidthDp * 0.78f, (cfg.screenHeightDp - 236).coerceAtLeast(180).toFloat()).dp
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(side).clip(RoundedCornerShape(22.dp))
                            .background(Color.White).padding(16.dp),
                    ) { image?.let { Image(it, t(R.string.home_qr_code), Modifier.fillMaxSize(), filterQuality = FilterQuality.None) } }
                }
            }
        }
        if (qr?.isFailure == true) description(t(R.string.qr_this_is_too_long_for_a_qr_code_try_a_s), key = "too-long")
    }
}
