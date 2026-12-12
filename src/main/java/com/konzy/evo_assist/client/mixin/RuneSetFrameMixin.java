package com.konzy.evo_assist.client.mixin;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.features.mine.RuneSetStats;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class RuneSetFrameMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "extract", at = @At("HEAD"))
    private void evoassist$beginRuneSetFrame(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        RuneSetStats.beginFrame(minecraft.gui.screen(), EvoAssistClient.statisticsScope());
    }

    @Inject(method = "extract", at = @At("RETURN"))
    private void evoassist$endRuneSetFrame(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        RuneSetStats.endFrame();
    }
}
