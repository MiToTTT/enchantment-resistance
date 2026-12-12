package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 雪行（《极寒之书》专属，靴子，无等级）。
 *
 * <p>把原版「皮靴能走细雪」的能力下放给带雪行的任意靴子：
 * 在 {@link PowderSnowBlock#canEntityWalkOnPowderSnow(Entity)} 开头补判。
 */
@Mixin(PowderSnowBlock.class)
public class SnowWalkMixin {

    @Unique
    private static final ResourceKey<Enchantment> SNOW_WALKER = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("enchantment_resistance", "snow_walker"));

    @Inject(method = "canEntityWalkOnPowderSnow", at = @At("HEAD"), cancellable = true)
    private static void snowWalk$allow(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        ItemStack boots = living.getItemBySlot(EquipmentSlot.FEET);
        if (boots.isEmpty()) {
            return;
        }
        ItemEnchantments enchantments = boots.getOrDefault(
                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) {
            return;
        }
        Holder<Enchantment> holder = living.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).get(SNOW_WALKER).orElse(null);
        if (holder != null && enchantments.getLevel(holder) > 0) {
            callback.setReturnValue(true);
        }
    }
}
