package moe.forpleuvoir.hiirosakura.functional.gameplay

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.QuadInstance
import moe.forpleuvoir.ibukigourd.util.mc
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.item.ItemStackRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.ARGB
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext

/**
 * 世界内的放置形态预览。
 *
 * 在锁定形态的目标格上提交该形态的模型(颜色带不透明度)并叠加一圈轮廓,
 * 由 `LevelRenderer#submitBlockOutline` 之后提交,与世界渲染共用同一批提交节点。
 * 轮盘打开时预览悬停项,否则预览当前生效的锁定项。
 *
 * 模型经 `submitCustomGeometry` 自写顶点:方块模型的 tint 通道只覆盖 tintIndex >= 0 的四边形,
 * 无法整体调节不透明度,自行提交四边形才能让透明度生效。
 */
object PlacementGhostRenderer {

    private const val OUTLINE_WIDTH = 2.0F

    private const val FULL_BRIGHT = 0xF000F0

    private val DIRECTIONS = Direction.entries

    @JvmStatic
    fun submit(poseStack: PoseStack, collector: SubmitNodeCollector, levelRenderState: LevelRenderState) {
        val choice = PlacementDirection.previewChoice() ?: return
        val level = mc.level ?: return
        val player = mc.player ?: return
        val alpha = PlacementDirection.ghostOpacity.coerceIn(0F, 1F)
        if (alpha <= 0F) return
        val hitResult = mc.hitResult as? BlockHitResult
        val pos = previewPos(player, level, hitResult, choice.state) ?: return
        val cameraPos = levelRenderState.cameraRenderState.pos
        val parts = ArrayList<BlockStateModelPart>()
        val model = mc.modelManager.getBlockStateModelSet()[choice.state]
        model.collectParts(RandomSource.create(42L), parts)
        val color = ARGB.colorFromFloat(alpha, 1F, 1F, 1F)
        poseStack.pushPose()
        poseStack.translate(pos.x - cameraPos.x, pos.y - cameraPos.y, pos.z - cameraPos.z)
        val blockEntitySubmitted = submitBlockEntity(poseStack, collector, levelRenderState, choice.state, pos)
        if (parts.isEmpty() && !blockEntitySubmitted) {
            val renderState = ItemStackRenderState()
            mc.itemModelResolver.updateForTopItem(
                renderState,
                ItemStack(choice.state.block),
                ItemDisplayContext.FIXED,
                level,
                mc.player,
                42,
            )
            renderState.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0)
        } else if (parts.isNotEmpty()) {
            collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock()) { pose, buffer ->
                val instance = QuadInstance()
                for (vertex in 0 until 4) instance.setColor(vertex, color)
                for (part in parts) {
                    for (direction in DIRECTIONS) {
                        for (quad in part.getQuads(direction)) buffer.putBakedQuad(pose, quad, instance)
                    }
                    for (quad in part.getQuads(null)) buffer.putBakedQuad(pose, quad, instance)
                }
            }
        }
        val shape = choice.state.getShape(level, pos)
        if (!shape.isEmpty) {
            collector.submitShapeOutline(
                poseStack,
                shape,
                RenderTypes.linesTranslucent(),
                ARGB.colorFromFloat(alpha, 0F, 1F, 0.667F),
                OUTLINE_WIDTH,
                false,
            )
        }
        poseStack.popPose()
    }

    /**
     * 预览所在的格子。
     *
     * 瞄准到方块且该形态放得下时取原版放置目标格;否则仅在菜单打开时沿视线取一个临时格。
     */
    private fun previewPos(
        player: LocalPlayer,
        level: Level,
        hitResult: BlockHitResult?,
        state: BlockState,
    ): BlockPos? {
        if (hitResult != null && hitResult.type == HitResult.Type.BLOCK) {
            val target = PlacementDirection.targetPos(hitResult)
            if (canPlaceAt(player, level, hitResult, target, state)) return target
        }
        if (!PlacementDirection.isMenuOpen()) return null
        return PlacementDirection.temporaryPreviewPos(player)
    }

    /**
     * 该形态此刻是否可以真的放在 [pos] 上。
     *
     * 交互距离按服务端 `handleUseItemOn` 的口径判定被点击的方块;其余条件与
     * `BlockItem#place` 一致:目标格可替换、形态能存活、目标格未被实体占用。
     */
    private fun canPlaceAt(
        player: LocalPlayer,
        level: Level,
        hitResult: BlockHitResult,
        pos: BlockPos,
        state: BlockState,
    ): Boolean {
        if (!player.isWithinBlockInteractionRange(hitResult.blockPos, 1.0)) return false
        if (!level.getBlockState(pos).canBeReplaced()) return false
        if (!state.canSurvive(level, pos)) return false
        return level.isUnobstructed(state, pos, CollisionContext.placementContext(player))
    }

    /**
     * 以方块实体渲染器提交该形态的方块实体模型(箱子、告示牌、床等)。
     *
     * 渲染状态经渲染器的 createRenderState 与 extractRenderState 抽取,相机位置取方块自身中心;
     * 不使用 BlockEntityRenderDispatcher.tryExtractRenderState,那条路径要求 hasLevel(),
     * 要求 isGloballyRendered 与 shouldRenderOffScreen 一致,并按世界相机距离裁剪。
     *
     * @return 是否找到并提交了方块实体模型
     */
    private fun submitBlockEntity(
        poseStack: PoseStack,
        collector: SubmitNodeCollector,
        levelRenderState: LevelRenderState,
        state: BlockState,
        pos: BlockPos,
    ): Boolean {
        val blockEntity = PlacementBlockEntities.create(state, pos) ?: return false
        val dispatcher = mc.blockEntityRenderDispatcher
        val renderer = dispatcher.getRenderer<BlockEntity, BlockEntityRenderState>(blockEntity) ?: return false
        val renderState = try {
            renderer.createRenderState().also {
                renderer.extractRenderState(blockEntity, it, 0F, Vec3.atCenterOf(pos), null)
            }
        } catch (t: Throwable) {
            return false
        }
        dispatcher.submit(renderState, poseStack, collector, levelRenderState.cameraRenderState)
        return true
    }

}
