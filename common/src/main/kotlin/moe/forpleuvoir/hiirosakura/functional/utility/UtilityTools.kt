package moe.forpleuvoir.hiirosakura.functional.utility

import moe.forpleuvoir.hiirosakura.functional.gameplay.CameraSwitcher
import moe.forpleuvoir.hiirosakura.functional.gameplay.PlacementDirection
import moe.forpleuvoir.hiirosakura.functional.utility.measure.Measurement
import moe.forpleuvoir.nebula.config.ConfigGroup

/**
 * 实用工具分类。
 */
object UtilityTools : ConfigGroup("utility_tools") {

    init {
        addConfig(PlacementDirection)
        addConfig(CameraSwitcher)
        addConfig(Measurement)
    }
}
