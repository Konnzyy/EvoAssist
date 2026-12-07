package com.konzy.evo_assist.client.mixin;

import com.konzy.evo_assist.client.features.boss.BossHealthTracker;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class BossSpawnChatMixin {
    @Inject(method = "addClientSystemMessage", at = @At("HEAD"))
    private void evoassist$spawnAnnouncement(Component message, CallbackInfo info) {
        // Includes EvoPlus's local announcements, which do not fire Fabric's receive event.
        BossHealthTracker.INSTANCE.observeSpawnMessage(message.getString());
    }
}
