package com.konzy.evo_assist.client.mixin;

import com.konzy.evo_assist.client.features.boss.BossHealthTracker;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClanArenaTeleportMixin {
    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void evoassist$arenaTeleport(ClientboundPlayerPositionPacket packet, CallbackInfo info) {
        BossHealthTracker.INSTANCE.onPlayerTeleport();
    }
}
