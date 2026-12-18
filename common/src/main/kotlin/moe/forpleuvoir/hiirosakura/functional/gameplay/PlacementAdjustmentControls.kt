package moe.forpleuvoir.hiirosakura.functional.gameplay

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Slider
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Switch
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.Property
import kotlin.math.roundToInt

/**
 * 与方向选择分离的档位选择区:每个可调属性一行。
 *
 * 布尔属性用 [Switch] 开关,其余属性用 [Slider] 滑条。
 *
 * @param adjustments 属性到当前取值的映射,决定行的顺序与初值
 * @param onValueChange 某个属性的取值被改动
 * @param onValueChangeFinished 取值提交完成
 * @param width 单行滑条宽度
 */
@Composable
internal fun PlacementAdjustmentControls(
    adjustments: Map<Property<*>, Any>,
    onValueChange: (Property<*>, Any) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 220.dp,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        for ((property, value) in adjustments) {
            val values = PlacementAdjustableStates.valuesOf(property)
            if (values.isEmpty()) continue
            Spacer(Modifier.height(8.dp))
            if (property is BooleanProperty) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        text = PlacementAdjustableStates.label(property),
                        style = TextStyle(color = Color.White.copy(alpha = 0.85F)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = value == true,
                        onCheckedChange = { checked ->
                            onValueChange(property, checked)
                            onValueChangeFinished?.invoke()
                        },
                    )
                }
            } else {
                val index = values.indexOf(value).coerceAtLeast(0)
                BasicText(
                    text = "${PlacementAdjustableStates.label(property)} ${PlacementAdjustableStates.valueText(values[index])}",
                    style = TextStyle(color = Color.White.copy(alpha = 0.85F)),
                )
                Spacer(Modifier.height(4.dp))
                Slider(
                    value = index.toFloat(),
                    onValueChange = { raw -> onValueChange(property, values[raw.roundToInt().coerceIn(0, values.lastIndex)]) },
                    modifier = Modifier.width(width),
                    valueRange = 0F..(values.size - 1).coerceAtLeast(1).toFloat(),
                    steps = (values.size - 2).coerceAtLeast(0),
                    onValueChangeFinished = onValueChangeFinished,
                    label = { BasicText("${index + 1} / ${values.size}") },
                )
            }
        }
    }
}

/**
 * 打开界面时的档位初值:可调属性取当前锁定形态的取值,没有锁定形态时取候选状态自身的默认值。
 */
internal fun initialAdjustments(options: List<PlacementChoice>): Map<Property<*>, Any> {
    val base = options.firstOrNull()?.state ?: return emptyMap()
    val defaults = PlacementAdjustableStates.defaults(base)
    if (defaults.isEmpty()) return defaults
    val locked = PlacementDirection.activeChoice()?.takeIf { it.state.block === base.block }?.state ?: return defaults
    val result = LinkedHashMap<Property<*>, Any>()
    for ((property, value) in defaults) result[property] = PlacementAdjustableStates.valueOf(locked, property) ?: value
    return result
}
