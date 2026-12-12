package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.GladiatorAttackContext;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public class PlayerMixin {

    @Shadow
    private boolean canCriticalAttack(Entity entity) {
        return false;
    }

    @Shadow
    private boolean isSweepAttack(
            boolean fullStrengthAttack,
            boolean criticalAttack,
            boolean knockbackAttack
    ) {
        return false;
    }

    @Inject(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;getEnchantedDamage(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/damagesource/DamageSource;)F"
            )
    )
    private void gladiator$checkSweepBeforeDamage(
            Entity entity,
            CallbackInfo info
    ) {
        Player player = (Player) (Object) this;

        float attackStrengthScale =
                player.getAttackStrengthScale(0.5F);

        boolean fullStrengthAttack =
                attackStrengthScale > 0.9F;

        boolean knockbackAttack =
                player.isSprinting() && fullStrengthAttack;

        boolean criticalAttack =
                fullStrengthAttack &&
                        this.canCriticalAttack(entity);

        boolean sweepAttack =
                this.isSweepAttack(
                        fullStrengthAttack,
                        criticalAttack,
                        knockbackAttack
                );

        boolean actuallyHitsMultipleTargets =
                sweepAttack && this.hasSweepVictim(entity);

        GladiatorAttackContext.beginAttack(
                actuallyHitsMultipleTargets
        );
    }

    private boolean hasSweepVictim(Entity primaryTarget) {
        Player player = (Player) (Object) this;

        for (LivingEntity nearby : player.level().getEntitiesOfClass(
                LivingEntity.class,
                primaryTarget.getBoundingBox()
                        .inflate(1.0D, 0.25D, 1.0D)
        )) {
            if (nearby != player
                    && nearby != primaryTarget
                    && !player.isAlliedTo(nearby)) {

                if (nearby instanceof ArmorStand armorStand
                        && armorStand.isMarker()) {
                    continue;
                }

                if (player.distanceToSqr(nearby) < 9.0D) {
                    return true;
                }
            }
        }

        return false;
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void gladiator$endAttack(
            Entity entity,
            CallbackInfo info
    ) {
        GladiatorAttackContext.endAttack();
    }
}