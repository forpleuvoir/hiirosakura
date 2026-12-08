package moe.forpleuvoir.hiirosakura.mixin.client;

import moe.forpleuvoir.hiirosakura.functional.gameplay.PlacementDirection;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerImplMixin {

    @ModifyVariable(method = "send", at = @At("HEAD"), argsOnly = true)
    public Packet<?> hiirosakura$placemedDirectionRotate(Packet<?> packet) {
        return PlacementDirection.rewriteMovePacket(packet);
    }
}
