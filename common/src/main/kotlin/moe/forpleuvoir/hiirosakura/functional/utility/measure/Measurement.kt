package moe.forpleuvoir.hiirosakura.functional.utility.measure

import moe.forpleuvoir.ibukigourd.config.item.configKeyCode
import moe.forpleuvoir.ibukigourd.config.item.configKeybind
import moe.forpleuvoir.ibukigourd.config.item.configVector2f
import moe.forpleuvoir.ibukigourd.input.Keybind
import moe.forpleuvoir.ibukigourd.input.Keyboard
import moe.forpleuvoir.ibukigourd.util.math.Vector2f
import moe.forpleuvoir.nebula.config.ConfigGroup
import moe.forpleuvoir.nebula.config.item.configBoolean
import moe.forpleuvoir.nebula.config.item.configInt

/**
 * 世界内测量工具的配置组。
 *
 * 轮盘选择工具为当前手持物品赋予工具能力并激活;手持已激活工具的绑定物品时右键锚定一点。
 * 按住测量修饰键时:右键清除目标锚点、左键清除全部锚点、滚轮调整形状半径、中键切换椭圆半轴;关闭工具统一在轮盘中进行。
 */
object Measurement : ConfigGroup("measurement") {

    val wheel by configKeybind("wheel", Keybind { openMeasureWheel() })

    val modifier by configKeyCode("modifier", Keyboard.LEFT_CONTROL)

    val radiusStep by configInt("radius_step", 1, 1, 16)

    val maxRadius by configInt("max_radius", 32, 1, 512)

    val maxShapeMarkers by configInt("max_shape_markers", 4096, 64, 65536)

    val seeThrough by configBoolean("see_through", true)

    internal val hudPositionConfig = configVector2f(
        "hud_position",
        Vector2f(0.01f, 0.02f),
        Vector2f(0f, 0f),
        Vector2f(1f, 1f),
    )

}
