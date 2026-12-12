package com.example.enchantmentresistance.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 村民不卖带附魔的东西。
 *
 * <p>装备/工具/钓竿/弓保留交易、只剥附魔；附魔书整条移除。
 * 覆盖全部村民职业（{{@code Villager} 是统一的交易生成入口}）。
 */
@Mixin(Villager.class)
public class VillagerTradeMixin {

    @Inject(method = "updateTrades", at = @At("TAIL"))
    private void enchantmentResistance$stripEnchantedTrades(ServerLevel level, CallbackInfo callback) {
        com.example.enchantmentresistance.trade.EnchantedTradeFilter.apply(
                ((Merchant) (Object) this).getOffers());
    }
}
