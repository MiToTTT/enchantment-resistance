package com.example.enchantmentresistance;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class SecondWindHelper {

    private static final ResourceKey<Enchantment> SECOND_WIND = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("enchantment_resistance", "second_wind")
    );

    private SecondWindHelper() {
    }

    /**
     * 护符触发：把耐久直接压到 0。
     *
     * 不走 applyDamage，所以物品不会被判定为破坏；如果这件装备同时带着
     * 二次呼吸，就由它当场接管——恢复耐久并移除自身。
     */
    public static void shatter(ItemStack itemStack, LivingEntity owner) {
        if (!itemStack.isDamageableItem()) {
            return;
        }

        int maxDamage = itemStack.getMaxDamage();

        itemStack.setDamageValue(maxDamage);

        // 没有二次呼吸时这里返回 false，耐久就停在 0。
        tryTrigger(itemStack, owner, maxDamage);
    }

    public static boolean tryTrigger(
            ItemStack itemStack,
            LivingEntity owner,
            int damageAfterHit
    ) {
        if (!itemStack.isDamageableItem()) {
            return false;
        }

        if (damageAfterHit < itemStack.getMaxDamage()) {
            return false;
        }

        ItemEnchantments enchantments =
                itemStack.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return false;
        }

        Holder<Enchantment> secondWind = null;
        int level = 0;

        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.unwrapKey().isPresent()
                    && enchantment.unwrapKey().get().equals(SECOND_WIND)) {

                secondWind = enchantment;
                level = enchantments.getLevel(enchantment);
                break;
            }
        }

        if (secondWind == null || level <= 0) {
            return false;
        }


        int restoredDurability =
                itemStack.getMaxDamage() * level / 5;

        int restoredDamage =
                itemStack.getMaxDamage() - restoredDurability;

        itemStack.setDamageValue(restoredDamage);

        EnchantmentHelper.updateEnchantments(
                itemStack,
                mutable -> mutable.removeIf(enchantment ->
                        enchantment.unwrapKey().isPresent()
                                && enchantment.unwrapKey().get().equals(SECOND_WIND)
                )
        );

        owner.level().broadcastEntityEvent(owner, (byte) 70);

        return true;
    }
}