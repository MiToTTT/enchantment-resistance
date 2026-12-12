package com.example.enchantmentresistance.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 越共的隐身：独立的自定义效果，不碰原版隐身药水的效果实例。
 *
 * <p>本体不做任何事；隐身由 {@code VisibilityMixin} 在
 * {@link net.minecraft.world.entity.LivingEntity#updateInvisibilityStatus()} 末尾补判。
 * 这样药水隐身和越共隐身互不干扰。
 */
public final class VietCongEffect extends MobEffect {

    public static final String ID = "viet_cong_invisibility";

    public VietCongEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x2F7F5F);
    }
}
