package moe.forpleuvoir.hiirosakura.functional.gameplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import moe.forpleuvoir.compose_minecraft.platform.ui.draw.drawBlockState
import moe.forpleuvoir.hiirosakura.lang.GameplayLang
import moe.forpleuvoir.hiirosakura.ui.compat.closeScreen
import moe.forpleuvoir.hiirosakura.ui.compat.openComposeScreen
import moe.forpleuvoir.hiirosakura.ui.widget.radialmenu.RadialMenu
import moe.forpleuvoir.hiirosakura.ui.widget.radialmenu.rememberRadialMenuState
import moe.forpleuvoir.ibukigourd.input.MouseButton
import moe.forpleuvoir.ibukigourd.ui.sokitsu.theme.SokitsuTheme
import moe.forpleuvoir.ibukigourd.util.mc
import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionHand
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult

/**
 * 图标相机的偏航基准(度)。
 *
 * 图标相机固定在 +Z 看向 -Z,玩家看到的是法线朝向自己的那一面,两者观察方向相反,
 * 把玩家偏航换算成图标旋转时需要补半圈。
 */
internal const val ICON_VIEW_YAW_BASE = 180F

/**
 * 轮盘可读性上限:超过该数量的候选改用进度条界面。
 */
private const val MAX_WHEEL_OPTIONS = 8

/**
 * 方块 1 格占图标边长的比例。
 *
 * 图标相机随玩家视角旋转,立方体投影的最大边长可达 1 格边长的 √3 倍,
 * 因此该值不超过 1/√3,否则离屏纹理边缘会切掉方块轮廓。
 */
internal const val ICON_FILL = 0.55F

/**
 * 轮盘单个选项的方块展示边长。
 */
private val WHEEL_BLOCK_SIZE = 96.dp

/**
 * 轮盘标签里保留的属性名。
 */
private val LABEL_PROPERTIES = listOf(
    "facing", "axis", "rotation", "half", "type", "face", "orientation", "attachment", "hinge",
)

/**
 * 从状态字符串里取出可读的形态标签,例如 `facing=east,half=bottom` 取 `east bottom`。
 */
internal fun BlockState.shapeLabel(): String {
    val text = toString()
    val properties = text.substringAfter('[', "").substringBefore(']', "")
    if (properties.isBlank()) {
        return text.removePrefix("Block{minecraft:").substringBefore('}').substringAfter(':').replace('_', ' ')
    }
    val picked = properties.split(',')
        .map { it.trim() }
        .filter { entry -> LABEL_PROPERTIES.any { entry.startsWith("$it=") } }
        .joinToString(" ") { it.substringAfter('=') }
    return picked.ifEmpty { properties }
}

/**
 * 打开放置形态选择界面。
 *
 * 选项取自 [PlacementCandidates],即当前手持方块在本次瞄准下可放出的形态集合;
 * 候选数不超过 [MAX_WHEEL_OPTIONS] 时用轮盘,超过时用进度条;可选项不足两个时不打开。
 */
fun openPlacementDirectionMenu() {
    val player = mc.player ?: return
    val hitResult = mc.hitResult as? BlockHitResult ?: return
    if (hitResult.type != HitResult.Type.BLOCK) return
    val options = PlacementCandidates.solve(player, InteractionHand.MAIN_HAND, hitResult)
    if (options.size < 2) return
    val iconRotationX = player.xRot
    val iconRotationY = player.yRot + ICON_VIEW_YAW_BASE
    if (options.size > MAX_WHEEL_OPTIONS) {
        openPlacementDirectionSlider(options, iconRotationX, iconRotationY)
        return
    }
    openComposeScreen {
        SokitsuTheme {
            Box(Modifier.fillMaxSize()) {
            val state = rememberRadialMenuState()
            RadialMenu(
                options = options,
                modifier = Modifier.fillMaxSize(),
                state = state,
                startAngleDegree = -90f,
                optionsPerPage = options.size,
                optionContentSize = WHEEL_BLOCK_SIZE,
                onOptionClick = { option, button ->
                    if (option == null) return@RadialMenu
                    when (button) {
                        PlacementDirection.temporaryButton -> PlacementDirection.setTemporary(option)
                        PlacementDirection.globalButton    -> PlacementDirection.setGlobal(option)
                        else                               -> return@RadialMenu
                    }
                    closeScreen()
                },
                onEmptyClick = { button ->
                    if (button != MouseButton.RIGHT) PlacementDirection.clearAll()
                    closeScreen()
                },
                optionContent = { option, selected ->
                    val blockEntity = remember(option.state) {
                        PlacementBlockEntities.create(option.state, BlockPos.ZERO)
                    }
                    Canvas(
                        Modifier.size(WHEEL_BLOCK_SIZE),
                    ) {
                        drawBlockState(
                            state = option.state,
                            color = if (selected) Color.White else Color(0xFFB4B4B4),
                            blockEntity = blockEntity,
                            rotationX = iconRotationX,
                            rotationY = iconRotationY,
                            fill = ICON_FILL,
                        )
                    }
                },
                centerContent = { selected ->
                    SideEffect { PlacementDirection.setHovered(selected) }
                    val current = selected ?: PlacementDirection.activeChoice()
                    if (current != null) {
                        BasicText(
                            text = current.state.shapeLabel(),
                            style = TextStyle(color = Color.White),
                        )
                    }
                },
            )
            BasicText(
                text = GameplayLang.placementDirectionWheelHint().string,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                style = TextStyle(color = Color.White),
            )
            }
            DisposableEffect(Unit) {
                PlacementDirection.setMenuOpen(true)
                onDispose { PlacementDirection.setMenuOpen(false) }
            }
        }
    }
}
