package moe.forpleuvoir.hiirosakura.functional.utility.measure

import moe.forpleuvoir.hiirosakura.lang.MeasureLang
import moe.forpleuvoir.ibukigourd.util.mc
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult

/**
 * 右键锚定:从准星命中结果取锚点,只接受原版触及距离内的方块命中。
 */
object MeasureTargeting {

    @JvmStatic
    fun anchorAtCrosshair(mode: MeasureMode) {
        val hit = mc.hitResult as? BlockHitResult
        if (hit == null || hit.type != HitResult.Type.BLOCK) {
            MeasureNotices.toast(MeasureLang.hintNoBlock().string)
            return
        }
        MeasureState.addAnchor(mode, hit)
    }
}
