package moe.forpleuvoir.hiirosakura.functional.gameplay

import moe.forpleuvoir.ibukigourd.util.mc
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState

/**
 * 按 [BlockState] 构造对应的方块实体实例,供方块实体渲染器抽取渲染状态。
 *
 * 方块模型为空的方块(箱子、告示牌、床、旗帜等)几何全部来自方块实体渲染器,
 * 预览这类方块必须提供实例。
 */
internal object PlacementBlockEntities {

    private val types = HashMap<Block, BlockEntityType<*>?>()

    /**
     * 构造 [state] 对应的方块实体实例,挂到当前世界的 Level 上。
     *
     * @return 该状态没有方块实体,或构造失败时为 null
     */
    fun create(state: BlockState, pos: BlockPos): BlockEntity? {
        val type = typeOf(state.block) ?: return null
        val blockEntity = try {
            type.create(pos, state)
        } catch (t: Throwable) {
            null
        } ?: return null
        mc.level?.let { blockEntity.setLevel(it) }
        return blockEntity
    }

    private fun typeOf(block: Block): BlockEntityType<*>? {
        if (types.containsKey(block)) return types[block]
        val type = BuiltInRegistries.BLOCK_ENTITY_TYPE
            .firstOrNull { candidate -> candidate.isValid(block.defaultBlockState()) }
        types[block] = type
        return type
    }

}
