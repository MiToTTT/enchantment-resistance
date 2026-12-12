package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.GladiatorAttackContext;
import com.mojang.datafixers.util.Either;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.function.Predicate;

@Mixin(PiercingWeapon.class)
public class PiercingWeaponMixin {

    @Inject(method = "attack", at = @At("HEAD"))
    private void gladiator$beginPiercingAttack(
            LivingEntity attacker,
            net.minecraft.world.entity.EquipmentSlot hand,
            CallbackInfo info
    ) {
        GladiatorAttackContext.beginAttack(false);
    }

    @Redirect(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitEntitiesAlong(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/component/AttackRange;Ljava/util/function/Predicate;Lnet/minecraft/world/level/ClipContext$Block;)Lcom/mojang/datafixers/util/Either;"
            )
    )
    private Either<BlockHitResult, Collection<EntityHitResult>>
    gladiator$checkPiercingTargets(
            Entity attacker,
            AttackRange attackRange,
            Predicate<Entity> matching,
            ClipContext.Block blockClipType
    ) {

        Either<BlockHitResult, Collection<EntityHitResult>> result =
                ProjectileUtil.getHitEntitiesAlong(
                        attacker,
                        attackRange,
                        matching,
                        blockClipType
                );

        result.ifLeft(blockHit ->
                GladiatorAttackContext.beginAttack(false)
        );

        result.ifRight(entityHits ->
                GladiatorAttackContext.beginAttack(entityHits.size() > 1)
        );

        return result;
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void gladiator$endPiercingAttack(
            LivingEntity attacker,
            net.minecraft.world.entity.EquipmentSlot hand,
            CallbackInfo info
    ) {
        GladiatorAttackContext.endAttack();
    }
}