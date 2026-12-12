package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.item.Transcendence;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 突破（Limit Break）留在物品上的隐形许可：某附魔最高能到几级。
 *
 * <p>附魔确认时只把「这次方案里实际出现的附魔」的突破许可写给物品；即使没滚到上限，
 * 物品也保留以后升到该等级的资格。铁砧合成时目标物品用这个许可放宽原版上限。
 *
 * <p>许可能不能从书传给装备：只有**仪式出的、带突破等级的附魔书**能传（见
 * {@link #ritualGrants}），普通/附魔台做的书不传，避免拿廉价书刷许可。
 */
public final class LimitBreaks {

    private LimitBreaks() {
    }

    /** 物品身上的突破上限表；没有就是空表。 */
    public static Map<String, Integer> of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Map.of();
        }
        return stack.getOrDefault(ModComponents.LIMIT_BREAK, LimitBreak.EMPTY).caps();
    }

    /** 附魔确认时只给方案里实际出现的附魔写许可。 */
    public static void grant(ItemStack gear, KnowledgeContext context, List<EnchantPlan.Entry> entries) {
        Map<String, Integer> caps = new HashMap<>(of(gear));
        for (EnchantPlan.Entry entry : entries) {
            Integer cap = context.breakthroughs().get(entry.enchantment());
            if (cap != null) {
                caps.merge(entry.enchantment(), cap, Math::max);
            }
        }
        if (!caps.isEmpty()) {
            gear.set(ModComponents.LIMIT_BREAK, new LimitBreak(caps));
        }
    }

    /**
     * 仪式出的突破书能给出的上限：带 {@link ModComponents#RITUAL_BREAK} 标记，
     * 且书里存的等级超过该附魔的原版上限。
     */
    public static Map<String, Integer> ritualGrants(ItemStack book) {
        if (book == null || book.isEmpty()
                || !book.getOrDefault(ModComponents.RITUAL_BREAK, false)) {
            return Map.of();
        }
        Map<String, Integer> grants = new HashMap<>();
        for (ItemEnchantments stored : new ItemEnchantments[]{
                book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY),
                book.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)}) {
            for (Holder<Enchantment> holder : stored.keySet()) {
                int level = stored.getLevel(holder);
                if (level > holder.value().getMaxLevel()) {
                    grants.merge(PlanGenerator.idOf(holder), level, Math::max);
                }
            }
        }
        return grants;
    }

    /**
     * 铁砧上的有效上限：目标物品自己的许可 + 祭品里「仪式突破书」给的许可。
     * 祭品是普通书 / 普通物品时不贡献（防止用廉价书传许可）。
     */
    public static int cap(ItemStack target, ItemStack sacrifice, Enchantment enchantment) {
        String id = idOf(target, enchantment);
        if (id == null) {
            id = idOf(sacrifice, enchantment);
        }
        if (id == null) {
            return 0;
        }
        return Math.max(of(target).getOrDefault(id, 0),
                ritualGrants(sacrifice).getOrDefault(id, 0));
    }

    /** 铁砧结果要继承的许可：目标自己的 + 仪式突破书给的。 */
    public static Map<String, Integer> inherit(ItemStack target, ItemStack sacrifice) {
        Map<String, Integer> caps = new HashMap<>(of(target));
        for (Map.Entry<String, Integer> entry : ritualGrants(sacrifice).entrySet()) {
            caps.merge(entry.getKey(), entry.getValue(), Math::max);
        }
        return caps;
    }

    /** 在两件物品的附魔里找这个附魔实例对应的注册名（铁砧内部拿到的是实例，不是名字）。 */
    private static String idOf(ItemStack stack, Enchantment enchantment) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        for (ItemEnchantments enchantments : new ItemEnchantments[]{
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY),
                stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)}) {
            for (Holder<Enchantment> holder : enchantments.keySet()) {
                if (holder.value() == enchantment) {
                    return PlanGenerator.idOf(holder);
                }
            }
        }
        return null;
    }

    /** 物品上实际超过 V 的附魔补上可见的「超越！」。 */
    public static void markTranscendence(ItemStack gear) {
        Transcendence transcendence = gear.getOrDefault(ModComponents.TRANSCENDENCE, Transcendence.EMPTY);
        for (ItemEnchantments enchantments : new ItemEnchantments[]{
                gear.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY),
                gear.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)}) {
            for (Holder<Enchantment> holder : enchantments.keySet()) {
                if (enchantments.getLevel(holder) > PlanService.TRANSCENDENCE_LEVEL) {
                    transcendence = transcendence.plus(PlanGenerator.idOf(holder));
                }
            }
        }
        if (!transcendence.enchantments().isEmpty()) {
            gear.set(ModComponents.TRANSCENDENCE, transcendence);
        }
    }
}
