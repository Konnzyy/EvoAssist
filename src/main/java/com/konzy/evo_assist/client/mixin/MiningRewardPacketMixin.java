package com.konzy.evo_assist.client.mixin;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.features.mine.MiningTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class MiningRewardPacketMixin {
    @Inject(method = "handleBlockUpdate", at = @At("TAIL"))
    private void serverBlockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo info) {
        if (!Minecraft.getInstance().isSameThread()) return;
        EvoAssistClient.refreshStatisticsScope();
        var counter = MiningTracker.getInstance();
        if (counter != null) counter.serverBlockUpdate(packet.getPos(), packet.getBlockState());
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("TAIL"))
    private void serverSectionBlockUpdate(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo info) {
        if (!Minecraft.getInstance().isSameThread()) return;
        EvoAssistClient.refreshStatisticsScope();
        var counter = MiningTracker.getInstance();
        if (counter != null) packet.runUpdates(counter::serverBlockUpdate);
    }

    @Inject(method = "setActionBarText", at = @At("HEAD"))
    private void actionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo info) {
        receive(packet.text());
    }

    @Inject(method = "handleSystemChat", at = @At("HEAD"))
    private void overlayChat(ClientboundSystemChatPacket packet, CallbackInfo info) {
        if (packet.overlay()) receive(packet.content());
    }

    private static void receive(Component message) {
        if (!Minecraft.getInstance().isSameThread()) return;
        EvoAssistClient.refreshStatisticsScope();
        var counter = MiningTracker.getInstance();
        if (counter != null) counter.updateActionBar(message);
    }
}
