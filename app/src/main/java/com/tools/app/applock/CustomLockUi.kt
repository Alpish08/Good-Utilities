package com.tools.app.applock

import com.tools.app.R
import com.tools.app.ui.t
import com.tools.app.ui.OneUiIcons
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.ui.theme.SamsungFont

/** UI state for App lock's own lock screen, driven by LockActivity. */
class CustomLockState {
    var revealed by mutableStateOf(false)
    var pinMode by mutableStateOf(false)
    var fingerprintAvailable by mutableStateOf(true)
    var message by mutableStateOf(t(R.string.lock_enter_your_tools_pin))
    var error by mutableStateOf(false)
    var entered by mutableStateOf("")
    var pinLength by mutableIntStateOf(0)
    var shake by mutableIntStateOf(0)
    var busy by mutableStateOf(false)
    /** Landscape: where the lock card's icon column ends (px from the top) once it has moved aside for the PIN pad. */
    var iconBottomPx by androidx.compose.runtime.mutableFloatStateOf(0f)
}

private val White = Color.White
private val Red = Color(0xFFFF6B6B)

/** Drawn over the lock card: the Tools PIN pad (no dim). Empty while Samsung's fingerprint sheet is up. */
@Composable
fun CustomLockUi(
    state: CustomLockState,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onUseFingerprint: () -> Unit,
) {
    AnimatedVisibility(state.revealed, enter = fadeIn(tween(280)), exit = fadeOut(tween(150))) {
        AnimatedContent(
            targetState = state.pinMode,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "lockMode",
        ) { pin ->
            // Fingerprint: Samsung's sheet is on screen over the bare card.
            if (pin) PinPanel(state, onDigit, onDelete, onUseFingerprint) else Box(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PinPanel(state: CustomLockState, onDigit: (Char) -> Unit, onDelete: () -> Unit, onUseFingerprint: () -> Unit) {
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (!landscape) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f))
            PinContent(state, onDigit, onDelete, onUseFingerprint, dotsBottom = 34.dp)
        }
        return
    }
    // Landscape: the lock card's icon and name have moved into the half away from the fingerprint sensor; the PIN line
    // and dots go right under them, and the keypad is centred in the other half.
    val sensorRight = LockCard.sensorOnRight(androidx.compose.ui.platform.LocalContext.current)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val under = with(density) { state.iconBottomPx.toDp() } + 14.dp
    androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {
        val iconSide: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            Column(Modifier.weight(1f).fillMaxSize().padding(top = under), horizontalAlignment = Alignment.CenterHorizontally) {
                PinHeader(state, dotsTop = 12.dp)
            }
        }
        val padSide: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            Column(
                Modifier.weight(1f).fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) { PinPad(state, onDigit, onDelete, onUseFingerprint) }
        }
        if (sensorRight) { iconSide(); padSide() } else { padSide(); iconSide() }
    }
}

@Composable
private fun PinContent(
    state: CustomLockState, onDigit: (Char) -> Unit, onDelete: () -> Unit, onUseFingerprint: () -> Unit,
    dotsBottom: androidx.compose.ui.unit.Dp,
) {
    PinHeader(state, dotsBottom = dotsBottom)
    PinPad(state, onDigit, onDelete, onUseFingerprint)
}

/** "Enter your PIN" (or the error) and the dots. */
@Composable
private fun PinHeader(state: CustomLockState, dotsTop: androidx.compose.ui.unit.Dp = 18.dp, dotsBottom: androidx.compose.ui.unit.Dp = 0.dp) {
    Text(
        state.message, fontFamily = SamsungFont, fontSize = 15.sp, fontWeight = FontWeight.Medium,
        color = if (state.error) Red else White.copy(alpha = 0.9f), textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 32.dp),
    )
    Box(Modifier.padding(top = dotsTop, bottom = dotsBottom)) {
        PinDots(state.entered.length, state.pinLength, state.shake, White)
    }
}

@Composable
private fun PinPad(state: CustomLockState, onDigit: (Char) -> Unit, onDelete: () -> Unit, onUseFingerprint: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Scramble numbers: a fresh order every time the lock shows, so where you tap gives nothing away.
    val order = androidx.compose.runtime.remember {
        if (PinStore.scrambled(ctx)) "0123456789".toList().shuffled(java.security.SecureRandom()).joinToString("") else "1234567890"
    }
    PinKeypad(
        order = order,
        color = White, onDigit = onDigit, onDelete = onDelete, enabled = !state.busy,
        leftKey = if (state.fingerprintAvailable) ({
            Box(
                Modifier.size(64.dp).clip(CircleShape).clickable(onClick = onUseFingerprint),
                contentAlignment = Alignment.Center,
            ) { Icon(OneUiIcons.Fingerprint, t(R.string.lock_use_fingerprint), tint = White, modifier = Modifier.size(30.dp)) }
        }) else null,
    )
}

