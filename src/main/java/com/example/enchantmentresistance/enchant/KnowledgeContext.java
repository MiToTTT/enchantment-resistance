package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.item.KnowledgeBookItem;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import com.example.enchantmentresistance.item.KnowledgeData;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 两格书槽里的书汇总出来的“知识环境”：扩哪些线、哪些附魔 +1、哪些附魔能突破多少。
 */
public final class KnowledgeContext {

    private final List<String> keys;
    private final Map<String, Integer> maxLevels;
    private final Map<String, Integer> boosts;
    private final int errorLevel;

    private KnowledgeContext(List<String> keys, Map<String, Integer> maxLevels,
                             Map<String, Integer> boosts, int errorLevel) {
        this.keys = keys;
        this.maxLevels = maxLevels;
        this.boosts = boosts;
        this.errorLevel = errorLevel;
    }

    public static KnowledgeContext of(ItemStack... books) {
        List<String> keys = new ArrayList<>();
        Map<String, Integer> maxLevels = new HashMap<>();
        Map<String, Integer> boosts = new HashMap<>();
        int errorLevel = 0;

        for (ItemStack stack : books) {
            String key = KnowledgeBooks.keyOf(stack);
            if (key == null) {
                continue;
            }
            keys.add(key);
            KnowledgeData data = KnowledgeBookItem.dataOf(stack);
            errorLevel = Math.max(errorLevel, data.errorLevel());
            for (String id : data.boosts()) {
                boosts.merge(id, 1, Integer::sum);
            }
            for (KnowledgeData.Breakthrough breakthrough : data.breakthroughs()) {
                maxLevels.merge(breakthrough.enchantment(), breakthrough.maxLevel(), Math::max);
            }
        }
        return new KnowledgeContext(List.copyOf(keys), Map.copyOf(maxLevels),
                Map.copyOf(boosts), errorLevel);
    }

    /** 这本书扩的附魔线。 */
    public List<String> keys() {
        return this.keys;
    }

    /** 某附魔实际能达到的上限（有突破词条就放宽）。 */
    public int maxLevel(String enchantment, int vanilla) {
        return this.maxLevels.getOrDefault(enchantment, vanilla);
    }

    /** 书名上写的突破上限：附魔 → 最高等级（同名取最高）。 */
    public Map<String, Integer> breakthroughs() {
        return this.maxLevels;
    }

    /** 变体书（深海/丛林/极寒）是哪一个；没有就是 null。 */
    public String variantKey() {
        for (String key : this.keys) {
            if (key.equals("deepsea") || key.equals("jungle") || key.equals("extremecold")) {
                return key;
            }
        }
        return null;
    }

    /** 变体书对应的基础线（深海→海洋、丛林→森林、极寒→寒冬）。 */
    public String variantBaseKey() {
        String variant = variantKey();
        return switch (variant == null ? "" : variant) {
            case "deepsea" -> "ocean";
            case "jungle" -> "forest";
            case "extremecold" -> "winter";
            default -> null;
        };
    }

    /** 带 +1 词条的附魔 → +1 次数（两本书同名叠到 2）。 */
    public Map<String, Integer> boosts() {
        return this.boosts;
    }

    /** 某附魔的 +1 次数。 */
    public int boostCount(String enchantment) {
        return this.boosts.getOrDefault(enchantment, 0);
    }

    /** 两本书里最高的错误知识等级。 */
    public int errorLevel() {
        return this.errorLevel;
    }

    /**
     * 书组的稳定签名：同一组书（含隐藏的突破 / +1 词条）得到同一份方案。
     * 排序后再拼，避免两个槽的先后顺序影响签名。
     */
    public String signature() {
        StringBuilder sb = new StringBuilder();
        List<String> sortedKeys = new ArrayList<>(this.keys);
        java.util.Collections.sort(sortedKeys);
        sb.append(String.join(",", sortedKeys)).append('|');
        this.maxLevels.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> sb.append(e.getKey()).append('=').append(e.getValue()).append(';'));
        sb.append('|');
        this.boosts.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> sb.append(e.getKey()).append('=').append(e.getValue()).append(';'));
        sb.append('|').append(this.errorLevel);
        return sb.toString();
    }

    public boolean isEmpty() {
        return this.keys.isEmpty() && this.boosts.isEmpty() && this.errorLevel == 0;
    }
}
