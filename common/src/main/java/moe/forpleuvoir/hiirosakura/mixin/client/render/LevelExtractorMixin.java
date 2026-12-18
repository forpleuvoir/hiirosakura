package moe.forpleuvoir.hiirosakura.mixin.client.render;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import moe.forpleuvoir.hiirosakura.functional.gameplay.CameraSwitcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {

    // Fourth Camera#entity() invocation: the LocalPlayer identity gate.
    @ModifyExpressionValue(
        method = "extractVisibleEntities",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;entity()Lnet/minecraft/world/entity/Entity;",
            ordinal = 3
        )
    )
    private Entity hiirosakura$renderLocalPlayerWhenCameraSwitched(Entity original) {
        if (!CameraSwitcher.isSwitched()) {
            return original;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && !player.isSpectator() ? player : original;
    }

}
