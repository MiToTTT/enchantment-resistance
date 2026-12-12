package com.example.enchantmentresistance.client.mixin;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    @Inject(
            method = "handleEntityEvent",
            at = @At("HEAD")
    )
    private void enchantmentResistance$handleEntityEvent(
            ClientboundEntityEventPacket packet,
            CallbackInfo info
    ) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.level == null) {
            return;
        }

        var entity = packet.getEntity(minecraft.level);

        if (entity == null) {
            return;
        }

        if (packet.getEventId() == 69) {
            minecraft.particleEngine.createTrackingEmitter(
                    entity,
                    ParticleTypes.TOTEM_OF_UNDYING,
                    30
            );

            minecraft.level.playLocalSound(
                    entity.getX(),
                    entity.getY(),
                    entity.getZ(),
                    SoundEvents.TOTEM_USE,
                    entity.getSoundSource(),
                    1.0F,
                    1.0F,
                    false
            );

            return;
        }

        if (packet.getEventId() == 70) {
            minecraft.particleEngine.createTrackingEmitter(
                    entity,
                    ParticleTypes.ENCHANT,
                    120
            );

            minecraft.level.playLocalSound(
                    entity.getX(),
                    entity.getY(),
                    entity.getZ(),
                    SoundEvents.ENCHANTMENT_TABLE_USE,
                    entity.getSoundSource(),
                    0.8F,
                    1.2F,
                    false
            );
        }

        if (packet.getEventId() == 71) {
            minecraft.level.playLocalSound(
                    entity.getX(),
                    entity.getY(),
                    entity.getZ(),
                    SoundEvents.WITHER_SPAWN,
                    entity.getSoundSource(),
                    1.0F,
                    1.0F,
                    false
            );
        }
    }
}