package moe.forpleuvoir.hiirosakura.mixin.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import moe.forpleuvoir.hiirosakura.functional.gameplay.PlacementGhostRenderer;
import moe.forpleuvoir.hiirosakura.functional.utility.measure.MeasureRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Inject(method = "submitBlockOutline", at = @At("RETURN"))
    public void hiirosakura$submitPlacementGhost(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, LevelRenderState levelRenderState, CallbackInfo ci) {
        PlacementGhostRenderer.submit(poseStack, submitNodeCollector, levelRenderState);
        MeasureRenderer.submit(poseStack, submitNodeCollector, levelRenderState);
    }
}
