package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让「越共隐身」这个自定义效果也参与隐身状态判定。
 *
 * <p>不覆盖原版逻辑：在 {@code updateInvisibilityStatus} 末尾补一句，
 * 原版隐身（药水）与越共隐身彼此独立。
 */
@Mixin(LivingEntity.class)
public class VisibilityMixin {

    @Inject(method = "updateInvisibilityStatus", at = @At("TAIL"))
    private void enchantmentResistance$vietCongInvisible(CallbackInfo callback) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.hasEffect(EnchantmentResistance.VIET_CONG_EFFECT)) {
            self.setInvisible(true);
        }
    }
}
