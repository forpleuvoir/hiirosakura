package moe.forpleuvoir.hiirosakura.functional.utility.measure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import moe.forpleuvoir.hiirosakura.lang.MeasureLang
import moe.forpleuvoir.hiirosakura.ui.compat.closeScreen
import moe.forpleuvoir.hiirosakura.ui.compat.openComposeScreen
import moe.forpleuvoir.hiirosakura.ui.widget.radialmenu.RadialMenu
import moe.forpleuvoir.hiirosakura.ui.widget.radialmenu.rememberRadialMenuState
import moe.forpleuvoir.ibukigourd.input.MouseButton
import moe.forpleuvoir.ibukigourd.ui.item.ItemIcon
import moe.forpleuvoir.ibukigourd.ui.sokitsu.theme.SokitsuTheme

/**
 * 打开测量工具轮盘:左键选中模式即为当前手持物品临时赋予该工具并立即激活它。
 *
 * 已激活工具的扇区保持高亮,并在有绑定物品时显示对应物品图标。
 */
fun openMeasureWheel() {
    openComposeScreen {
        SokitsuTheme {
            Box(Modifier.fillMaxSize()) {
                val menuState = rememberRadialMenuState()
                val options = MeasureMode.entries
                RadialMenu(
                    options = options,
                    modifier = Modifier.fillMaxSize(),
                    state = menuState,
                    startAngleDegree = -90f,
                    optionsPerPage = options.size,
                    optionActive = { MeasureState.isActive(it) },
                    optionContentSize = 96.dp,
                    onOptionClick = { option, button ->
                        when (button) {
                            MouseButton.LEFT -> {
                                if (option != null) {
                                    MeasureState.selectFromWheel(option)
                                    closeScreen()
                                }
                            }

                            MouseButton.RIGHT -> closeScreen()
                            else -> Unit
                        }
                    },
                    onEmptyClick = { closeScreen() },
                    optionContent = { option, selected ->
                        val active = MeasureState.isActive(option)
                        val boundStack = if (active) MeasureState.wheelBoundStack(option) else null
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (boundStack != null) {
                                ItemIcon(
                                    stack = boundStack,
                                    size = DpSize(32.dp, 32.dp),
                                    showTooltip = false,
                                    scaleOnHover = 1f,
                                )
                            }
                            BasicText(
                                text = MeasureLang.modeName(option).string,
                                style = TextStyle(color = if (selected) Color.White else Color(0xFFB4B4B4)),
                            )
                        }
                    },
                    centerContent = { selected ->
                        val current = selected?.let { MeasureLang.modeName(it).string }
                        if (current != null) {
                            BasicText(text = current, style = TextStyle(color = Color.White))
                        }
                    },
                )
                BasicText(
                    text = MeasureLang.wheelHint().string,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp),
                    style = TextStyle(color = Color.White),
                )
            }
        }
    }
}
