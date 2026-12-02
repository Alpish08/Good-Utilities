package com.tools.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.tools.app.R
import com.tools.app.ui.ListRow
import com.tools.app.ui.OneUiScaffold
import com.tools.app.ui.OneUiSwitch
import com.tools.app.ui.RadioDot
import com.tools.app.ui.card
import com.tools.app.ui.cardList
import com.tools.app.ui.sectionLabel
import com.tools.app.ui.t
import com.tools.app.ui.theme.OneUiTheme

/**
 * The Tabs widget's settings, opened from One UI Home (long-press the widget › Settings): the pill behind the tabs on
 * or off, and light, dark or following the system's dark mode. Changes apply to the widget straight away.
 */
class TabsWidgetSettings : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        // Placing the widget never needs this page (configuration is optional), so leaving it always keeps the widget.
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        val widget = TabsWidget()
        setContent {
            OneUiTheme {
                var background by remember { mutableStateOf(TabsWidget.Style.background(this, id)) }
                var mode by remember { mutableIntStateOf(TabsWidget.Style.mode(this, id)) }
                fun apply() { TabsWidget.Style.save(this, id, background, mode); widget.update(this, id) }
                val systemDark = com.tools.app.ui.theme.OneUi.colors.isDark
                val dark = when (mode) { TabsWidget.Style.LIGHT -> false; TabsWidget.Style.DARK -> true; else -> systemDark }
                val preview = remember(dark, background) { widget.draw(dark, background).asImageBitmap() }
                OneUiScaffold(title = t(R.string.tabs_widget_settings), onBack = ::finish) {
                    // The widget as it will look, on a wallpaper-like backdrop that shows the pill (or its absence).
                    item("preview") {
                        Box(
                            Modifier
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF3B5B7A), Color(0xFF7A5E8C), Color(0xFFC98B6B)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(preview, null, Modifier.fillMaxWidth(0.88f).padding(horizontal = 8.dp))
                        }
                    }
                    card("background") {
                        ListRow(
                            t(R.string.home_background), summary = t(R.string.tabs_widget_background_summary),
                            trailing = { OneUiSwitch(background) },
                            onClick = { background = !background; apply() },
                        )
                    }
                    sectionLabel(t(R.string.tabs_widget_color_mode))
                    cardList(
                        listOf(
                            TabsWidget.Style.SYSTEM to t(R.string.tabs_widget_follow_system),
                            TabsWidget.Style.LIGHT to t(R.string.tabs_widget_light),
                            TabsWidget.Style.DARK to t(R.string.tabs_widget_dark),
                        ),
                        key = { "mode-${it.first}" },
                    ) { (value, label) ->
                        ListRow(label, leading = { RadioDot(mode == value) }, onClick = { mode = value; apply() })
                    }
                }
            }
        }
    }
}
