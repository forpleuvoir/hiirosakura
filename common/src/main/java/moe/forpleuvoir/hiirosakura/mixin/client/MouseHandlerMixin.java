package moe.forpleuvoir.hiirosakura.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import moe.forpleuvoir.hiirosakura.functional.utility.measure.MeasureItemTrigger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 测量工具的滚轮与中键输入:只在无界面、无覆盖层且处于游戏内时交给测量交互处理。
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void hiirosakura$measureScroll(long handle, double xoffset, double yoffset, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (handle == 0L || handle != mc.getWindow().handle()) return;
        if (mc.gui.screen() != null || mc.gui.overlay() != null || mc.player == null) return;
        if (MeasureItemTrigger.tryModifierScroll(yoffset)) {
            ci.cancel();
        }
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void hiirosakura$measureModifierMiddleClick(long handle, MouseButtonInfo rawButtonInfo, int action, CallbackInfo ci) {
        if (action != InputConstants.PRESS || rawButtonInfo.button() != InputConstants.MOUSE_BUTTON_MIDDLE) return;
        Minecraft mc = Minecraft.getInstance();
        if (handle == 0L || handle != mc.getWindow().handle()) return;
        if (mc.gui.screen() != null || mc.gui.overlay() != null || mc.player == null) return;
        if (MeasureItemTrigger.tryModifierMiddleClick()) {
            ci.cancel();
        }
    }
}
