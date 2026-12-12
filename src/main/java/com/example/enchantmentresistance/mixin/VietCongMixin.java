package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 越共（《丛林之书》专属，头盔，无等级）。
 *
 * <p>状态机：
 * <ul>
 *   <li>IDLE → 条件满足时进入 CHARGING</li>
 *   <li>CHARGING：累计 20 tick，条件断了回 IDLE 并清零</li>
 *   <li>ACTIVE：蓄满，持续刷新隐身（40 tick）</li>
 *   <li>GRACE：条件断了，独立宽限计时 10 tick；期间重新满足条件立即回 ACTIVE，
 *       剩余宽限保留；宽限耗尽才移除效果并回 IDLE（蓄力清零）</li>
 * </ul>
 * 隐身用自定义效果 {@link EnchantmentResistance#VIET_CONG_EFFECT}，不碰原版药水隐身。
 */
@Mixin(Player.class)
public class VietCongMixin {

    @Unique
    private static final ResourceKey<Enchantment> VIET_CONG = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("enchantment_resistance", "viet_cong"));

    private static final int IDLE = 0;
    private static final int CHARGING = 1;
    private static final int ACTIVE = 2;
    private static final int GRACE = 3;

    /** 蓄力需要的 tick。 */
    private static final int CHARGE_TICKS = 20;

    /** 条件破除后的宽限 tick。 */
    private static final int GRACE_TICKS = 10;

    /** 当前状态（int 默认 0 = IDLE，不依赖字段初始化）。 */
    @Unique
    private int enchantmentResistance$state;

    @Unique
    private int enchantmentResistance$leafTicks;

    /** 独立维护的宽限计时器（不依赖效果剩余时长）。 */
    @Unique
    private int enchantmentResistance$graceTicks;

    @Inject(method = "tick", at = @At("TAIL"))
    private void vietCong$tick(CallbackInfo callback) {
        Player player = (Player) (Object) this;
        if (player.level().isClientSide()) {
            return;
        }
        boolean condition = meetsCondition(player);
        switch (this.enchantmentResistance$state) {
            case IDLE -> {
                if (condition) {
                    this.enchantmentResistance$leafTicks = 1;
                    this.enchantmentResistance$state = CHARGING;
                }
            }
            case CHARGING -> {
                if (!condition) {
                    this.enchantmentResistance$leafTicks = 0;
                    this.enchantmentResistance$state = IDLE;
                } else if (++this.enchantmentResistance$leafTicks >= CHARGE_TICKS) {
                    this.enchantmentResistance$state = ACTIVE;
                    this.enchantmentResistance$graceTicks = GRACE_TICKS;
                    refresh(player);
                    if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                        com.example.enchantmentresistance.Advancements.award(serverPlayer, "viet_cong");
                    }
                }
            }
            case ACTIVE -> {
                if (condition) {
                    refresh(player);
                } else {
                    this.enchantmentResistance$state = GRACE;
                }
            }
            case GRACE -> {
                if (condition) {
                    // 宽限期内重新满足条件：立即恢复，不重新蓄力；剩余宽限保留
                    this.enchantmentResistance$state = ACTIVE;
                    refresh(player);
                    if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                        com.example.enchantmentresistance.Advancements.award(serverPlayer, "viet_cong");
                    }
                } else if (--this.enchantmentResistance$graceTicks <= 0) {
                    player.removeEffect(EnchantmentResistance.VIET_CONG_EFFECT);
                    this.enchantmentResistance$state = IDLE;
                    this.enchantmentResistance$leafTicks = 0;
                } else {
                    // 宽限期内保持效果不走完
                    refresh(player);
                }
            }
            default -> this.enchantmentResistance$state = IDLE;
        }
    }

    /** 刷新隐身（40 tick 的余量足够覆盖宽限）。 */
    @Unique
    private static void refresh(Player player) {
        MobEffectInstance current = player.getEffect(EnchantmentResistance.VIET_CONG_EFFECT);
        // 效果持续 40 tick；剩余时间超过 20 tick 时无需重复创建实例/刷新。
        // 若被牛奶等方式清除，current 为 null，下一 tick 会立即补回。
        if (current == null || current.getDuration() <= 20) {
            player.addEffect(new MobEffectInstance(EnchantmentResistance.VIET_CONG_EFFECT, 40, 0,
                    false, false, true));
        }
    }

    /** 潜行、在树叶下、且头盔上有越共。 */
    @Unique
    private static boolean meetsCondition(Player player) {
        if (!player.isShiftKeyDown() || player.isSprinting()) {
            return false;
        }
        // 先检查头盔附魔，避免无关玩家每 tick 都读取上方三个方块。
        if (!hasVietCong(player)) {
            return false;
        }
        var pos = player.blockPosition();
        boolean underLeaves = false;
        for (int dy = 1; dy <= 3 && !underLeaves; dy++) {
            underLeaves = player.level().getBlockState(pos.above(dy)).is(BlockTags.LEAVES);
        }
        return underLeaves;
    }

    /** 头盔上有没有越共。 */
    @Unique
    private static boolean hasVietCong(Player player) {
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        ItemEnchantments enchantments = helmet.getOrDefault(
                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) {
            return false;
        }
        Holder<Enchantment> holder = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).get(VIET_CONG).orElse(null);
        return holder != null && enchantments.getLevel(holder) > 0;
    }
}
