package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.item.KnowledgeBooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

/**
 * 游商：1.25% 概率出售一本智识之书（只卖基础书，不卖变体，书是干净的）。
 *
 * <p>价格按企划「大量绿宝石 + 某种群系特殊资源」：32 绿宝石 + 1 个特殊材料。
 * 特殊材料除海洋之心外企划没写具体物品，这里先按群系给常理物品，等平衡时再改。
 */
@Mixin(WanderingTrader.class)
public class WanderingTraderMixin {

    private static final List<String> BASE_BOOKS = List.of(
            "ocean", "forest", "winter", "desert", "badlands", "nether", "end");

    @Unique
    private boolean enchantmentResistance$bookTradeRolled;

    @Inject(method = "updateTrades", at = @At("TAIL"))
    private void enchantmentResistance$addBookTrade(ServerLevel level, CallbackInfo callback) {
        if (this.enchantmentResistance$bookTradeRolled) {
            return;
        }
        this.enchantmentResistance$bookTradeRolled = true;
        RandomSource random = level.getRandom();
        if (random.nextFloat() >= 0.0125F) {
            return;
        }
        String key = BASE_BOOKS.get(random.nextInt(BASE_BOOKS.size()));
        Item book = KnowledgeBooks.get(key);
        Item special = specialOf(key);
        if (book == null || special == null) {
            return;
        }
        MerchantOffer offer = new MerchantOffer(
                new ItemCost(Items.EMERALD, 32),
                Optional.of(new ItemCost(special, 1)),
                new ItemStack(book), 1, 2, 0.05F);
        ((Merchant) this).getOffers().add(offer);
    }

    /** 游商也不要卖带附魔的装备（比如那柄附魔铁镐）。 */
    @Inject(method = "updateTrades", at = @At("TAIL"))
    private void enchantmentResistance$stripEnchantedTrades(ServerLevel level, CallbackInfo callback) {
        com.example.enchantmentresistance.trade.EnchantedTradeFilter.apply(
                ((Merchant) this).getOffers());
    }

    private static Item specialOf(String key) {
        return switch (key) {
            case "ocean" -> Items.HEART_OF_THE_SEA;
            case "forest" -> Items.SWEET_BERRIES;
            case "winter" -> Items.BLUE_ICE;
            case "desert" -> Items.CACTUS;
            case "badlands" -> Items.TERRACOTTA;
            case "nether" -> Items.BLAZE_ROD;
            case "end" -> Items.ENDER_EYE;
            default -> null;
        };
    }
}
