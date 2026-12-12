package com.konzy.evo_assist.client.mixin;

import com.konzy.evo_assist.client.compat.diamondworld.DiamondWorldPackets;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.network.protocol.common.custom.CustomPacketPayload$1")
abstract class DiamondWorldPayloadMixin {
    @ModifyExpressionValue(
            method = "decode(Lnet/minecraft/network/FriendlyByteBuf;)Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/FriendlyByteBuf;readIdentifier()Lnet/minecraft/resources/Identifier;")
    )
    private Identifier evoassist$observeDiamondWorld(Identifier id, FriendlyByteBuf buffer) {
        if (DiamondWorldPackets.CHANNEL.equals(id)) DiamondWorldPackets.observe(buffer);
        return id;
    }
}
