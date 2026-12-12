package com.example.enchantmentresistance;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class VoidProtectionHelper {

    private static final ResourceKey<Enchantment> VOID_PROTECTION = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("enchantment_resistance", "void_protection")
    );

    private VoidProtectionHelper() {
    }

    public static boolean tryTrigger(
            ServerPlayer player,
            ServerLevel level
    ) {
        if (!hasVoidProtection(player.getItemBySlot(EquipmentSlot.HEAD))
                && !hasVoidProtection(player.getItemBySlot(EquipmentSlot.CHEST))
                && !hasVoidProtection(player.getItemBySlot(EquipmentSlot.LEGS))
                && !hasVoidProtection(player.getItemBySlot(EquipmentSlot.FEET))) {
            return false;
        }

        /*
         * 先寻找安全位置。
         */
        SafeLandingSearch.Result result =
                SafeLandingSearch.find(player);

        /*
         * 没找到安全位置，就让原版虚空伤害继续。
         */
        if (result == null) {
            return false;
        }

        /*
         * 找到了安全位置，传送玩家。
         */
        player.teleportTo(
                result.position().getX() + 0.5D,
                result.position().getY(),
                result.position().getZ() + 0.5D
        );
        player.level().broadcastEntityEvent(player, (byte) 71);

        /*
         * 清除传送前的下落速度，
         * 避免传送后继续带着原来的速度运动。
         */
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);

        /*
         * 重置坠落距离。
         */
        player.fallDistance = 0.0F;

        /*
         * 所有穿戴的护甲都移除“虚空的加护”。
         */
        removeVoidProtection(
                player.getItemBySlot(EquipmentSlot.HEAD)
        );
        removeVoidProtection(
                player.getItemBySlot(EquipmentSlot.CHEST)
        );
        removeVoidProtection(
                player.getItemBySlot(EquipmentSlot.LEGS)
        );
        removeVoidProtection(
                player.getItemBySlot(EquipmentSlot.FEET)
        );

        /*
         * 触发成功。
         * LivingEntityMixin 收到 true 后会取消这次虚空伤害。
         */
        return true;
    }

    private static boolean hasVoidProtection(ItemStack itemStack) {
        ItemEnchantments enchantments =
                itemStack.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return false;
        }

        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.unwrapKey().isPresent()
                    && enchantment.unwrapKey().get().equals(VOID_PROTECTION)) {
                return enchantments.getLevel(enchantment) > 0;
            }
        }

        return false;
    }

    private static void removeVoidProtection(ItemStack itemStack) {
        ItemEnchantments enchantments =
                itemStack.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return;
        }

        boolean hasVoidProtection = false;

        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.unwrapKey().isPresent()
                    && enchantment.unwrapKey().get().equals(VOID_PROTECTION)) {
                hasVoidProtection = true;
                break;
            }
        }

        if (!hasVoidProtection) {
            return;
        }

        EnchantmentHelper.updateEnchantments(
                itemStack,
                mutable -> mutable.removeIf(enchantment ->
                        enchantment.unwrapKey().isPresent()
                                && enchantment.unwrapKey().get().equals(VOID_PROTECTION)
                )
        );
    }
}