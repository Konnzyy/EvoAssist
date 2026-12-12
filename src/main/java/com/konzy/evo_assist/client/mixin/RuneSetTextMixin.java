package com.konzy.evo_assist.client.mixin;

import com.konzy.evo_assist.client.features.mine.RuneSetStats;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiTextRenderState.class)
abstract class RuneSetTextMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void evoassist$observeRuneSetText(Font font, FormattedCharSequence text, Matrix3x2fc pose,
            int x, int y, int color, int background, boolean shadow, boolean outline, ScreenRectangle scissor,
            CallbackInfo ci) {
        int screenX = Math.round(pose.m00() * x + pose.m10() * y + pose.m20());
        int screenY = Math.round(pose.m01() * x + pose.m11() * y + pose.m21());
        RuneSetStats.observeText(text, screenX, screenY);
    }
}
