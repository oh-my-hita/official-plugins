package com.stupidtree.hita.ui.appearance

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Shapes
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Surface
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.ThemeController
import java.util.Locale
import kotlin.math.roundToInt

class AppearanceUiPlugin : ComposeUiPlugin {
    override val id = "com.stupidtree.hita.ui.appearance"
    override val displayName = "外观与字体"
    override val requiresApi = 7

    override fun createView(context: Context, host: PluginUiHost): View = ComposeView(context).apply {
        setContent {
            val theme = remember(host) { host.service(ThemeController.KEY) }
            AppearanceSettings(context, theme)
        }
    }
}

private data class Choice(val id: String, val label: String)

private data class Palette(
    val choice: Choice,
    val lightAccent: Color,
    val darkAccent: Color,
)

// Match the official profiles' accent values without adding a UI-plugin dependency.
private val palettes = listOf(
    Palette(Choice("classic", "经典"), Color(0xFF2F5BFF), Color(0xFF7DA2FF)),
    Palette(Choice("fresh", "清新"), Color(0xFF0B7A64), Color(0xFF5EEAD4)),
    Palette(Choice("focus", "专注"), Color(0xFF6D28D9), Color(0xFFC4B5FD)),
    Palette(Choice("high_contrast", "高对比"), Color(0xFF0F172A), Color(0xFFF8FAFC)),
)
private val presets = palettes.map { it.choice }

private val styles = listOf(
    Choice("classic", "经典"),
    Choice("apple_glass", "玻璃"),
    Choice("cyber", "赛博"),
    Choice("sora_cloud", "晴空"),
    Choice("p5", "P5"),
    Choice("deep_space", "深空"),
    Choice("sumi", "墨色"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettings(context: Context, theme: ThemeController?) {
    // The SDK has no night-mode getter. Use the host's effective UI configuration on entry.
    val configuredDark = isSystemInDarkTheme()
    var dark by remember(theme, configuredDark) { mutableStateOf(configuredDark) }
    var preset by remember(theme) { mutableStateOf(theme?.colorPreset() ?: "classic") }
    var style by remember(theme) { mutableStateOf(theme?.themeStyle() ?: "classic") }
    var fontPercent by remember(theme) {
        mutableStateOf(((theme?.fontScale() ?: 1f) * 100).roundToInt().coerceIn(85, 130))
    }
    val enabled = theme != null
    val palette = palettes.firstOrNull { it.choice.id == preset } ?: palettes.first()
    val accent = if (dark) palette.darkAccent else palette.lightAccent
    val colors = if (dark) {
        darkColors(primary = accent, background = Color(0xFF121621), surface = Color(0xFF1C2230))
    } else {
        lightColors(primary = accent, background = Color(0xFFF4F6FC), surface = Color.White)
    }
    val tokens = remember(theme, style) { theme?.tokens() }
    val cardRadius = (tokens?.cornerRadiusDp ?: 16f).coerceIn(4f, 24f)
    val shapes = Shapes(
        small = RoundedCornerShape((cardRadius / 2).dp),
        medium = RoundedCornerShape(cardRadius.dp),
    )

    fun applyFont(percent: Int) {
        if (theme?.setFontScale(percent / 100f) == true) {
            // The host applies the setting on its next screen; keep this preview in place.
            fontPercent = percent
        }
    }

    MaterialTheme(colors = colors, shapes = shapes) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("外观与字体", style = MaterialTheme.typography.h6)
                if (!enabled) {
                    Text("当前宿主不支持修改外观设置。", style = MaterialTheme.typography.body2)
                }

                SettingsCard("配色") {
                    ChoiceGroup(presets, preset, enabled) { id ->
                        if (theme?.setColorPreset(id) == true) {
                            preset = id
                            context.hostActivity()?.recreate()
                        }
                    }
                }

                SettingsCard("显示模式") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = dark, enabled = enabled, role = Role.Switch) { checked ->
                                theme?.setNightMode(checked)
                                dark = checked
                            },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("深色模式", modifier = Modifier.weight(1f))
                        Switch(
                            checked = dark,
                            enabled = enabled,
                            colors = SwitchDefaults.colors(checkedThumbColor = accent),
                            onCheckedChange = null,
                        )
                    }
                }

                SettingsCard("主题风格") {
                    ChoiceGroup(styles, style, enabled) { id ->
                        if (theme?.setThemeStyle(id) == true) {
                            style = id
                            context.hostActivity()?.recreate()
                        }
                    }
                    tokens?.let {
                        Text(
                            "组件参数：圆角 ${tokens.cornerRadiusDp.toInt()}dp · " +
                                "间距 ${tokens.spacingDp.toInt()}dp · 玻璃 " +
                                String.format(Locale.ROOT, "%.2f", tokens.glassAlpha),
                            style = MaterialTheme.typography.caption,
                        )
                    }
                }

                SettingsCard("字体缩放 · $fontPercent%") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { applyFont((fontPercent - 5).coerceAtLeast(85)) },
                            enabled = enabled && fontPercent > 85,
                        ) { Text("A− 缩小") }
                        OutlinedButton(
                            onClick = { applyFont((fontPercent + 5).coerceAtMost(130)) },
                            enabled = enabled && fontPercent < 130,
                        ) { Text("A+ 放大") }
                    }
                }

                SettingsCard("预览") {
                    val styleLabel = styles.firstOrNull { it.id == style }?.label ?: style
                    val presetLabel = presets.firstOrNull { it.id == preset }?.label ?: preset
                    Text("${presetLabel}配色 · ${styleLabel}风格", style = MaterialTheme.typography.caption)
                    Text("今天也要按自己的节奏前进。", fontSize = (16f * fontPercent / 100).sp)
                    Text("字号预览立即更新，宿主其他界面在下次打开时应用。", style = MaterialTheme.typography.caption)
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), elevation = 0.dp) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.subtitle1, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceGroup(
    choices: List<Choice>,
    current: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colors
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        choices.forEach { choice ->
            val selected = choice.id == current
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (selected) colors.primary.copy(alpha = 0.14f) else colors.surface,
                border = BorderStroke(
                    1.dp,
                    if (selected) colors.primary else colors.onSurface.copy(alpha = 0.24f),
                ),
            ) {
                Text(
                    text = choice.label,
                    modifier = Modifier
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                        ) { if (!selected) onSelect(choice.id) }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.55f),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

private fun Context.hostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext?.takeIf { it !== this }?.hostActivity()
    else -> null
}
