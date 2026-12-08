package moe.forpleuvoir.hiirosakura.mixin.client;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 {@link BlockItem#getPlacementState(BlockPlaceContext)}，供候选求解复用原版的放置状态判定。
 *
 * 该方法在 {@code StandingAndWallBlockItem} 等子类中被覆写，调用经由虚分派指回覆写实现。
 */
@Mixin(BlockItem.class)
public interface BlockItemInvoker {

    @Invoker("getPlacementState")
    BlockState invokeGetPlacementState(BlockPlaceContext context);
}
