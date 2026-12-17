package moe.forpleuvoir.hiirosakura.functional.utility.measure

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction

/**
 * 一次测量锚定。
 *
 * [pos] 为命中的方块格坐标;[face] 为命中面,圆形与椭圆以首锚点的命中面确定形状平面。
 */
data class MeasureAnchor(val pos: BlockPos, val face: Direction)
