package com.konzy.evo_assist.client.mixin;

import com.konzy.evo_assist.client.features.boss.BossHealthTracker;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
abstract class BossHealthOverlayMixin {
    @Inject(method = "update", at = @At("TAIL"))
    private void evoassist$bossHealth(ClientboundBossEventPacket packet, CallbackInfo info) {
        packet.dispatch(BossHealthTracker.INSTANCE);
    }

    @Inject(method = "reset", at = @At("TAIL"))
    private void evoassist$clearBossHealth(CallbackInfo info) {
        BossHealthTracker.INSTANCE.clearBars();
    }
}
