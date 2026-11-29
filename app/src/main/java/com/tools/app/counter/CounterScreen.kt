package com.tools.app.counter

import android.view.HapticFeedbackConstants
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.R
import com.tools.app.ui.ListRow
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OneUiScaffold
import com.tools.app.ui.OverflowMenu
import com.tools.app.ui.SelectionActions
import com.tools.app.ui.SelectionCheck
import com.tools.app.ui.Tip
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolSplit
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.card
import com.tools.app.ui.cardList
import com.tools.app.ui.t
import com.tools.app.ui.theme.OneUi
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CounterTips get() = listOf(
    Tip(t(R.string.counter_tip_count_title), t(R.string.counter_tip_count)),
    Tip(t(R.string.counter_tip_select_title), t(R.string.counter_tip_select)),
)

/** Counter: a list of things you count; tap one to count it with big − and + buttons. */
@Composable
fun CounterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    remember { CounterStore.load(context) }
    val items by CounterStore.list.collectAsState()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Counter?>(null) }
    val current = items.firstOrNull { it.id == open }

    BackHandler(enabled = current != null) { open = null }
    // Opening a counter slides its page in over the list, like moving to a new page in the app (and back the reverse way).
    androidx.compose.animation.AnimatedContent(
        targetState = current?.id,
        transitionSpec = {
            val forward = targetState != null
            val dur = 570
            val move = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(dur, easing = com.tools.app.ui.theme.OneUiEasing)
            val fade = androidx.compose.animation.core.tween<Float>(dur, easing = com.tools.app.ui.theme.OneUiEasing)
            if (forward) {
                androidx.compose.animation.slideInHorizontally(move) { it }
                    .togetherWith(androidx.compose.animation.slideOutHorizontally(move) { -it / 4 } + androidx.compose.animation.fadeOut(fade, targetAlpha = 0.4f))
                    .apply { targetContentZIndex = 1f }
            } else {
                (androidx.compose.animation.slideInHorizontally(move) { -it / 4 } + androidx.compose.animation.fadeIn(fade, initialAlpha = 0.4f))
                    .togetherWith(
                        androidx.compose.animation.slideOutHorizontally(move) { it } +
                            androidx.compose.animation.scaleOut(fade, targetScale = 0.94f) +
                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(dur / 2, delayMillis = dur / 2)),
                    )
                    .apply { targetContentZIndex = -1f }
            }
        },
        label = "counterPage",
    ) { id ->
        val k = items.firstOrNull { it.id == id }
        if (id != null && k != null) {
            CounterPage(k, onBack = { open = null }, onEdit = { editing = k }, onDelete = {
                open = null; CounterStore.delete(context, setOf(k.id))
            })
        } else CounterList(items, onBack, onOpen = { open = it.id }, onNew = { creating = true })
    }

    if (creating || editing != null) CounterDialog(editing, onDismiss = { creating = false; editing = null }) { name, unit, value, goal ->
        val e = editing
        if (e != null) CounterStore.edit(context, e.id, name, unit, value, e.step, goal)
        else open = CounterStore.add(context, name, unit, value, 1.0, goal).id
        creating = false; editing = null
    }
}

@Composable
private fun CounterList(items: List<Counter>, onBack: () -> Unit, onOpen: (Counter) -> Unit, onNew: () -> Unit) {
    val context = LocalContext.current
    val c = OneUi.colors
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var removed by remember { mutableStateOf<List<Counter>>(emptyList()) }
    BackHandler(enabled = selecting) { selecting = false; selected = emptySet() }
    LaunchedEffect(removed) { if (removed.isNotEmpty()) { delay(6000); removed = emptyList() } }
    val allIds = items.map { it.id }

    OneUiScaffold(
        title = t(R.string.counter_title), onBack = onBack,
        selection = if (selecting) com.tools.app.ui.Selection(
            count = selected.size,
            allSelected = allIds.isNotEmpty() && selected.size == allIds.size,
            onToggleAll = { selected = if (selected.size == allIds.size) emptySet() else allIds.toSet() },
            onCancel = { selecting = false; selected = emptySet() },
        ) else null,
        bottomBar = if (selecting) ({
            SelectionActions(
                listOf(Triple(OneUiIcons.Delete, t(R.string.pdf_delete)) {
                    removed = CounterStore.delete(context, selected); selecting = false; selected = emptySet()
                }),
                enabled = selected.isNotEmpty(),
            )
        }) else null,
        actions = {
            ToolbarIcon(OneUiIcons.Add, t(R.string.counter_new), onNew)
            OverflowMenu(listOf(com.tools.app.ui.tipsItem(CounterTips)))
        },
    ) {
        if (removed.isNotEmpty()) {
            val gone = removed
            card("undo") {
                Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (gone.size == 1) t(R.string.counter_deleted) else t(R.string.counter_n_deleted, gone.size),
                        fontSize = 15.sp, color = c.text, modifier = Modifier.weight(1f),
                    )
                    Text(
                        t(R.string.reader_undo), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                        modifier = Modifier.clip(CircleShape).clickable { CounterStore.restore(context, gone); removed = emptyList() }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
        if (items.isEmpty()) {
            card("first") { ListRow(t(R.string.counter_add_first), summary = t(R.string.counter_add_first_summary), onClick = onNew) }
            return@OneUiScaffold
        }
        cardList(items, key = { it.id }) { k ->
            ListRow(
                k.name.ifBlank { t(R.string.counter_untitled) },
                summary = whenText(k.updated).takeIf { it.isNotEmpty() },
                leading = { SelectionCheck(selecting, k.id in selected) },
                leadingGap = false,
                trailing = {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatCount(k.value), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 1)
                        if (k.unit.isNotBlank()) Text(k.unit, fontSize = 12.sp, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(90.dp), textAlign = TextAlign.End)
                    }
                },
                onClick = { if (selecting) selected = if (k.id in selected) selected - k.id else selected + k.id else onOpen(k) },
                onLongClick = { if (!selecting) { selecting = true; selected = setOf(k.id) } },
            )
        }
    }
}

@Composable
private fun CounterPage(k: Counter, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val c = OneUi.colors
    var confirmReset by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val inc = k.step
    fun press(sign: Int) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        CounterStore.change(context, k.id, sign * inc)
    }

    ToolPage(
        k.name.ifBlank { t(R.string.counter_untitled) }, onBack,
        actions = {
            OverflowMenu(listOf(
                t(R.string.counter_edit) to onEdit,
                t(R.string.counter_reset) to { confirmReset = true },
                t(R.string.pdf_delete) to { confirmDelete = true },
            ))
        },
    ) {
        ToolSplit(0.55f, top = { m ->
            Column(m, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatCount(k.value), fontSize = 92.sp, lineHeight = 96.sp, fontWeight = FontWeight.ExtraBold, color = c.text, maxLines = 1)
                if (k.unit.isNotBlank()) Text(k.unit, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
                k.goal?.takeIf { it > 0 }?.let { goal ->
                    val p = (k.value / goal).toFloat().coerceIn(0f, 1f)
                    Box(Modifier.padding(top = 20.dp).width(200.dp).height(6.dp).clip(CircleShape).background(c.tonal)) {
                        Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(c.accent))
                    }
                    Text(t(R.string.counter_of_goal, formatCount(k.value), formatCount(goal)), fontSize = 13.sp, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }, bottom = { m ->
            Column(m, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundKey(false, c.tonal, c.text) { press(-1) }
                    RoundKey(true, c.accent, Color.White) { press(1) }
                }
            }
        })
    }

    if (confirmReset) OneUiDialog(
        t(R.string.counter_reset_title), { confirmReset = false },
        listOf(t(R.string.ui_cancel) to { confirmReset = false }, t(R.string.counter_reset) to { CounterStore.reset(context, k.id); confirmReset = false }),
    ) { Text(t(R.string.counter_reset_body), fontSize = 15.sp, color = c.textSecondary) }
    if (confirmDelete) OneUiDialog(
        t(R.string.card_delete, k.name.ifBlank { t(R.string.counter_untitled) }), { confirmDelete = false },
        listOf(t(R.string.ui_cancel) to { confirmDelete = false }, t(R.string.pdf_delete) to { confirmDelete = false; onDelete() }),
    ) { Text(t(R.string.counter_delete_body), fontSize = 15.sp, color = c.textSecondary) }
}

/** The big round − / + key: a drawn bar (and cross), so it reads the same in every font. */
@Composable
private fun RoundKey(plus: Boolean, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(88.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(30.dp).height(4.dp).clip(CircleShape).background(fg))
        if (plus) Box(Modifier.width(4.dp).height(30.dp).clip(CircleShape).background(fg))
    }
}

@Composable
private fun CounterDialog(edit: Counter?, onDismiss: () -> Unit, onSave: (String, String, Double, Double?) -> Unit) {
    val c = OneUi.colors
    var name by remember { mutableStateOf(edit?.name.orEmpty()) }
    var unit by remember { mutableStateOf(edit?.unit.orEmpty()) }
    var value by remember { mutableStateOf(edit?.let { formatCount(it.value) } ?: "0") }
    var goal by remember { mutableStateOf(edit?.goal?.let { formatCount(it) }.orEmpty()) }
    val v = parseCount(value)
    val g = if (goal.isBlank()) null else parseCount(goal)
    val ok = v != null && (goal.isBlank() || g != null)
    OneUiDialog(
        if (edit == null) t(R.string.counter_new) else t(R.string.counter_edit), onDismiss,
        listOf(t(R.string.ui_cancel) to onDismiss, (if (edit == null) t(R.string.card_create) else t(R.string.dns_save)) to {
            if (ok) onSave(name, unit, v!!, g)
        }),
    ) {
        Field(name, { name = it.take(40) }, t(R.string.counter_name_optional), number = false, modifier = Modifier.fillMaxWidth())
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Labelled(t(R.string.counter_value), Modifier.weight(1f)) { Field(value, { value = it.take(12) }, "0", number = true, modifier = Modifier.fillMaxWidth()) }
            Labelled(t(R.string.counter_unit), Modifier.weight(1f)) { Field(unit, { unit = it.take(20) }, t(R.string.counter_unit_hint), number = false, modifier = Modifier.fillMaxWidth()) }
        }
        Labelled(t(R.string.counter_goal), Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Field(goal, { goal = it.take(12) }, t(R.string.id_optional), number = true, modifier = Modifier.fillMaxWidth())
        }
        if (!ok) Text(t(R.string.counter_check_numbers), fontSize = 13.sp, color = c.error, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
    }
}

@Composable
private fun Labelled(label: String, modifier: Modifier, field: @Composable () -> Unit) {
    Column(modifier) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OneUi.colors.textSecondary, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp))
        field()
    }
}

/** A popup text box: see-through with the popups' hairline, like Card balance's. */
@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, number: Boolean, modifier: Modifier) {
    val c = OneUi.colors
    BasicTextField(
        value, onChange, singleLine = true,
        textStyle = TextStyle(fontFamily = com.tools.app.ui.theme.SamsungFont, fontSize = 16.sp, color = c.text),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text,
            capitalization = if (number) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
        ),
        modifier = modifier.height(50.dp).clip(CircleShape)
            .background(com.tools.app.ui.popupFieldFill(c.isDark)).border(0.6.dp, com.tools.app.ui.pillEdge(c.isDark), CircleShape)
            .padding(horizontal = 18.dp),
        decorationBox = { inner ->
            Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint, fontSize = 16.sp, color = c.textSecondary, maxLines = 1)
                inner()
            }
        },
    )
}

private fun whenText(t: Long): String {
    if (t <= 0) return ""
    val sameDay = SimpleDateFormat("yyyyMMdd", Locale.US).let { it.format(Date(t)) == it.format(Date()) }
    return if (sameDay) java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(Date(t))
    else java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(Date(t))
}
