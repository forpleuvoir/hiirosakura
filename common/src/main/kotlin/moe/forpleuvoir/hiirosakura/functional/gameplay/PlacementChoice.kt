package moe.forpleuvoir.hiirosakura.functional.gameplay

import moe.forpleuvoir.hiirosakura.mixin.client.BlockItemInvoker
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult

/**
 * 一次放置锁定所采用的参数组。
 *
 * @property face 改写进命中面的方向
 * @property yRot 客户端伪造与该次放置期间出站包改写的偏航
 * @property xRot 同上,俯仰
 * @property state 该参数组经原版 `Block#getStateForPlacement` 得到的放置状态,仅用于展示与去重
 */
data class PlacementChoice(
    val face: Direction,
    val yRot: Float,
    val xRot: Float,
    val state: BlockState,
)

/**
 * 放置候选求解器。
 *
 * 枚举 命中面 x 偏航 x 俯仰 的参数组,用与真实放置一致的伪造上下文求值,
 * 过滤掉无法放置的结果后按状态去重,得到「手持方块本次可以放出的所有不同形态」。
 * 偏航按 22.5° 分档,因此 ROTATION_16 类方块能枚举出全部 16 个朝向。
 */
object PlacementCandidates {

    /**
     * 原版放置状态:经 `BlockItem#getPlacementState` 判定,
     * 因此 `StandingAndWallBlockItem`(旗帜、告示牌、头颅)会按朝向在墙面与地面形态之间选择。
     */
    private fun BlockItem.placementState(context: BlockPlaceContext): BlockState? =
        (this as BlockItemInvoker).invokeGetPlacementState(context)

    private val FACES = listOf(
        Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN,
    )

    /**
     * 偏航候选(度):22.5° 一档共 16 档,覆盖旗幡、头颅、告示牌等 ROTATION_16 方块的 16 向旋转。
     */
    private val YAWS = List(16) { it * 22.5F }

    private val PITCHES = listOf(0F, -90F, 90F)

    /**
     * @return 去重后的候选列表,按状态的字符串表示排序,与命中面、玩家朝向无关
     */
    fun solve(player: LocalPlayer, hand: InteractionHand, hitResult: BlockHitResult): List<PlacementChoice> {
        val stack = player.getItemInHand(hand)
        val item = stack.item as? BlockItem ?: return emptyList()
        val choices = ArrayList<PlacementChoice>()
        val seen = HashSet<BlockState>()
        PlacementDirection.withRotation(player) {
            for (face in FACES) {
                val forged = PlacementDirection.forgeHit(hitResult, face)
                for (yaw in YAWS) {
                    for (pitch in PITCHES) {
                        player.yRot = yaw
                        player.yHeadRot = yaw
                        player.xRot = pitch
                        val state = item.placementState(BlockPlaceContext(player, hand, stack, forged)) ?: continue
                        if (!seen.add(state)) continue
                        choices.add(PlacementChoice(face, yaw, pitch, state))
                    }
                }
            }
        }
        return choices.sortedBy { it.state.toString() }
    }

}
