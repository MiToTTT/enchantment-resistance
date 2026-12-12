package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.VoidProtectionHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import com.example.enchantmentresistance.SecondWindHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DeathProtection;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    @Unique
    private static final ResourceKey<Enchantment> AMULET = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("enchantment_resistance", "amulet")
    );

    @Inject(
            method = "checkTotemDeathProtection",
            at = @At("RETURN"),
            cancellable = true
    )
    private void enchantmentResistance$checkAmulet(
            DamageSource killingDamage,
            CallbackInfoReturnable<Boolean> cir
    ) {
        // 原版不死图腾已经成功触发。
        // 护符不抢原版图腾的优先级。
        if (cir.getReturnValue()) {
            return;
        }

        LivingEntity entity = (LivingEntity) (Object) this;

        // 与原版不死图腾保持相同的伤害限制。
        if (killingDamage.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        Holder<Enchantment> amulet = entity.level()
                .registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(AMULET);

        // 护腿 -> 靴子 -> 头盔 -> 胸甲 -> 主手
        EquipmentSlot[] slots = {
                EquipmentSlot.LEGS,
                EquipmentSlot.FEET,
                EquipmentSlot.HEAD,
                EquipmentSlot.CHEST,
                EquipmentSlot.MAINHAND
        };

        for (EquipmentSlot slot : slots) {
            ItemStack itemStack = entity.getItemBySlot(slot);

            if (itemStack.isEmpty()) {
                continue;
            }

            // 检查这个具体物品是否拥有护符。
            ItemEnchantments enchantments = itemStack.get(DataComponents.ENCHANTMENTS);
            if (enchantments == null || enchantments.getLevel(amulet) <= 0) {
                continue;
            }

            // 耐久必须 >= 1。
            if (!itemStack.isDamageableItem()
                    || itemStack.getDamageValue() >= itemStack.getMaxDamage()) {
                continue;
            }

            // 护符触发：
            // 将物品直接推到 0 点剩余耐久，
            // 但不调用会导致物品破坏的耐久消耗方法。
            // 带二次呼吸时由它当场接管恢复。
            SecondWindHelper.shatter(itemStack, entity);

            // 复用原版不死图腾的 DeathProtection 效果。
            ItemStack totemStack = new ItemStack(Items.TOTEM_OF_UNDYING);
            DeathProtection protection =
                    totemStack.get(DataComponents.DEATH_PROTECTION);

            if (protection != null) {
                entity.setHealth(1.0F);
                protection.applyEffects(totemStack, entity);
                entity.level().broadcastEntityEvent(entity, (byte) 69);
            }

            // 故意不发送原版 byte 35。
            // 所以现在不会出现不死图腾怼脸动画。
            cir.setReturnValue(true);
            return;
        }

    }
    @Inject(
            method = "hurtServer",
            at = @At("HEAD"),
            cancellable = true
    )
    private void enchantmentResistance$handleVoidProtection(
            ServerLevel level,
            DamageSource source,
            float damage,
            CallbackInfoReturnable<Boolean> cir
    ) {
        LivingEntity entity = (LivingEntity) (Object) this;

        if (!(entity instanceof ServerPlayer player)) {
            return;
        }

        if (!source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            return;
        }

        if (VoidProtectionHelper.tryTrigger(player, level)) {
            cir.setReturnValue(false);
        }
    }
}