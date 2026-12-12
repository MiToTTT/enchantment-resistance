package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.enchant.DeepSeaStrider;
import com.example.enchantmentresistance.enchant.LimitBreak;
import com.example.enchantmentresistance.enchant.LimitBreaks;
import com.example.enchantmentresistance.enchant.ModComponents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * 铁砧路径的调整：
 * <ul>
 *   <li>深海驾驭者与深海探索者互斥（原有）。</li>
 *   <li>物品带着突破（Limit Break）许可时，铁砧的等级上限按许可放宽；
 *       结果继承两件输入里更高的许可。</li>
 * </ul>
 */
@Mixin(AnvilMenu.class)
public class AnvilMenuMixin {

    @Shadow
    @Final
    private DataSlot cost;

    /** 铁砧合成时的等级上限：原版上限与物品突破许可取高。 */
    @Redirect(method = "createResult",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
    private int enchantmentResistance$limitBreakCap(Enchantment enchantment) {
        int vanilla = enchantment.getMaxLevel();
        AnvilMenu menu = (AnvilMenu) (Object) this;
        return Math.max(vanilla, LimitBreaks.cap(menu.getSlot(0).getItem(),
                menu.getSlot(1).getItem(), enchantment));
    }

    /** 铁砧结果再按目标物品的适用性过滤一遍：书可以带任意附魔，但打到镐上就不行。 */
    @Inject(method = "createResult", at = @At("TAIL"))
    private void enchantmentResistance$enforceApplicability(CallbackInfo callback) {
        AnvilMenu menu = (AnvilMenu) (Object) this;
        ItemStack result = menu.getSlot(2).getItem();
        if (result.isEmpty() || result.is(Items.ENCHANTED_BOOK) || result.is(Items.BOOK)) {
            return;
        }
        ItemEnchantments enchants = result.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchants.isEmpty()) {
            return;
        }
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(enchants);
        boolean changed = false;
        for (Holder<Enchantment> holder : enchants.keySet()) {
            if (!holder.value().canEnchant(result)) {
                mutable.set(holder, 0);
                changed = true;
            }
        }
        if (changed) {
            result.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
        }
    }

    @Inject(method = "createResult", at = @At("TAIL"))
    private void enchantmentResistance$carryLimitBreak(CallbackInfo callback) {
        AnvilMenu menu = (AnvilMenu) (Object) this;
        ItemStack result = menu.getSlot(2).getItem();
        if (result.isEmpty()) {
            return;
        }
        Map<String, Integer> caps = LimitBreaks.inherit(menu.getSlot(0).getItem(),
                menu.getSlot(1).getItem());
        if (!caps.isEmpty()) {
            result.set(ModComponents.LIMIT_BREAK, new LimitBreak(Map.copyOf(caps)));
        }
        LimitBreaks.markTranscendence(result);
    }

    @Inject(method = "createResult", at = @At("TAIL"))
    private void enchantmentResistance$stripDepthStrider(CallbackInfo callback) {
        if (!((Object) this instanceof AbstractContainerMenu menu)) {
            return;
        }
        ItemStack result = menu.getSlot(2).getItem();
        if (result.isEmpty()) {
            return;
        }
        ItemStack input = menu.getSlot(0).getItem();
        ItemStack additional = menu.getSlot(1).getItem();
        boolean inputRider = DeepSeaStrider.hasDeepSeaStrider(input);
        int addedStrider = DeepSeaStrider.depthStriderLevel(additional);
        DeepSeaStrider.stripDepthStrider(result);
        if (inputRider && addedStrider > 0) {
            // 把刚加进来的深海探索者那部分费用扣掉
            int unit = additional.is(net.minecraft.world.item.Items.ENCHANTED_BOOK)
                    ? Math.max(1, deepSeaStriderCost(additional) / 2)
                    : deepSeaStriderCost(additional);
            this.cost.set(Math.max(0, this.cost.get() - unit * addedStrider));
        }
    }

    private static int deepSeaStriderCost(ItemStack stack) {
        for (ItemEnchantments enchantments : DeepSeaStrider.enchantmentsOf(stack)) {
            for (var holder : enchantments.keySet()) {
                var key = holder.unwrapKey().orElse(null);
                if (key != null && key.identifier().equals(DeepSeaStrider.DEPTH_STRIDER_ID)) {
                    return holder.value().getAnvilCost();
                }
            }
        }
        return 0;
    }
}