package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.GladiatorAttackContext;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Enchantment.class)
public class EnchantmentMixin {

    private static final ResourceKey<Enchantment> GLADIATOR =
            ResourceKey.create(
                    Registries.ENCHANTMENT,
                    Identifier.fromNamespaceAndPath(
                            "enchantment_resistance",
                            "gladiator"
                    )
            );

    @Inject(
            method = "modifyDamage",
            at = @At("HEAD"),
            cancellable = true
    )
    private void gladiator$suppressDamage(
            ServerLevel serverLevel,
            int enchantmentLevel,
            ItemStack itemStack,
            Entity victim,
            DamageSource damageSource,
            MutableFloat amount,
            CallbackInfo info
    ) {
        if (!GladiatorAttackContext.isSuppressed()) {
            return;
        }

        Holder<Enchantment> gladiator =
                serverLevel.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(GLADIATOR);

        if ((Object) this == gladiator.value()) {
            info.cancel();
        }
    }
}