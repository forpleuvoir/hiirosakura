package moe.forpleuvoir.hiirosakura.functional.gameplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import moe.forpleuvoir.compose_minecraft.platform.ui.draw.drawBlockState
import moe.forpleuvoir.hiirosakura.lang.GameplayLang
import moe.forpleuvoir.hiirosakura.ui.compat.closeScreen
import moe.forpleuvoir.hiirosakura.ui.compat.openComposeScreen
import moe.forpleuvoir.ibukigourd.input.MouseButton
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Slider
import net.minecraft.core.BlockPos
import kotlin.math.roundToInt

/** 方块展示尺寸上限;实际尺寸取它与可用高度七成的较小值。 */
private val SLIDER_BLOCK_SIZE = 384.dp

/** 滑条宽度。 */
private val SLIDER_WIDTH = 480.dp

/**
 * 进度条形态的选择界面:上方展示方块,下方滑条指示当前候选与总数。
 *
 * 拖动滑条或滚轮切换候选,松手即按临时锁定键设置;全局锁定键任意位置按下即按全局锁定设置;
 * 右键关闭且不设置。
 */
fun openPlacementDirectionSlider(
    options: List<PlacementChoice>,
    iconRotationX: Float,
    iconRotationY: Float,
) {
    val current = PlacementDirection.activeChoice()?.state
    val initial = options.indexOfFirst { it.state == current }.coerceAtLeast(0)
    openComposeScreen {
        var index by remember { mutableIntStateOf(initial) }
            var adjustments by remember { mutableStateOf(initialAdjustments(options)) }
            fun current(target: Int) = options[target].copy(
                state = PlacementAdjustableStates.apply(options[target].state, adjustments),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(options) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull() ?: continue
                                when (event.type) {
                                    PointerEventType.Press  -> {
                                        if (change.isConsumed) continue
                                        when (buttonOf(event)) {
                                            PlacementDirection.globalButton -> {
                                                PlacementDirection.setGlobal(current(index))
                                                closeScreen()
                                                break
                                            }

                                            MouseButton.RIGHT             -> {
                                                closeScreen()
                                                break
                                            }

                                            PlacementDirection.temporaryButton -> if (options.size < 2) {
                                                PlacementDirection.setTemporary(current(index))
                                                closeScreen()
                                                break
                                            }

                                            else                          -> Unit
                                        }
                                    }

                                    PointerEventType.Scroll -> {
                                        if (change.scrollDelta.y != 0f) {
                                            val step = if (change.scrollDelta.y > 0f) -1 else 1
                                            index = (index + step).coerceIn(0, options.lastIndex)
                                            change.consume()
                                        }
                                    }

                                    else                    -> Unit
                                }
                            }
                        }
                    },
            ) {
                DisposableEffect(Unit) {
                    PlacementDirection.setMenuOpen(true)
                    onDispose { PlacementDirection.setMenuOpen(false) }
                }
                SideEffect { PlacementDirection.setHovered(current(index)) }
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val choice = current(index)
                    val blockEntity = remember(choice.state) {
                        PlacementBlockEntities.create(choice.state, BlockPos.ZERO)
                    }
                    BoxWithConstraints {
                        val side = minOf(SLIDER_BLOCK_SIZE, maxHeight * 0.7F)
                        Canvas(Modifier.size(side)) {
                            drawBlockState(
                                state = choice.state,
                                color = Color.White,
                                blockEntity = blockEntity,
                                rotationX = iconRotationX,
                                rotationY = iconRotationY,
                                fill = ICON_FILL,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    BasicText(choice.state.shapeLabel(), style = TextStyle(color = Color.White))
                    Spacer(Modifier.height(16.dp))
                    if (options.size >= 2) {
                        Slider(
                            value = index.toFloat(),
                            onValueChange = { index = it.roundToInt().coerceIn(0, options.lastIndex) },
                            modifier = Modifier.width(SLIDER_WIDTH),
                            valueRange = 0F..options.lastIndex.toFloat(),
                            steps = (options.size - 2).coerceAtLeast(0),
                            onValueChangeFinished = {
                                PlacementDirection.setTemporary(current(index))
                                closeScreen()
                            },
                            label = { BasicText("${index + 1} / ${options.size}") },
                        )
                    }
                    if (adjustments.isNotEmpty()) {
                        PlacementAdjustmentControls(
                            adjustments = adjustments,
                            onValueChange = { property, value -> adjustments = adjustments + (property to value) },
                            width = SLIDER_WIDTH,
                            onValueChangeFinished = {
                                PlacementDirection.setTemporary(current(index))
                                closeScreen()
                            },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        GameplayLang.placementDirectionSliderHint().string,
                        style = TextStyle(color = Color.White.copy(alpha = 0.75F)),
                    )
                }
            }
    }
}

/** 当前按下的鼠标键。 */
private fun buttonOf(event: PointerEvent): MouseButton? = when {
    event.buttons.isPrimaryPressed   -> MouseButton.LEFT
    event.buttons.isTertiaryPressed  -> MouseButton.MIDDLE
    event.buttons.isSecondaryPressed -> MouseButton.RIGHT
    event.buttons.isBackPressed      -> MouseButton.BUTTON_4
    event.buttons.isForwardPressed   -> MouseButton.BUTTON_5
    else                             -> null
}
