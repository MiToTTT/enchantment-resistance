package com.example.enchantmentresistance.enchant;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/**
 * 一份附魔方案。
 *
 * <p>两层的结构：
 * <ul>
 *   <li>{@code candidates}：第一层的三个方案。每个方案明示一到两条附魔种类，
 *       并且自带一个<b>内置等级总和</b>（也就是它 III 阶时的总和），玩家看不到。</li>
 *   <li>{@code chosen}：玩家选了第几个方案；{@code -1} 表示还停在第一层。</li>
 *   <li>{@code options}：选中方案后发出的三条成长路线。它们共享方案的内置总和，
 *       但各自在 I / II 阶有不同的当前总和。</li>
 * </ul>
 *
 * <p>方案本身不挂在物品上：由 {@link EnchantPlans} 按（玩家 UUID，物品注册名 + 书组签名）
 * 存在世界级存盘里，所以同一组书关掉界面再打开、换台、退出重进都不会重抽；换书是另一份。
 */
public record EnchantPlan(List<Candidate> candidates, int chosen, List<Option> options) {

    /**
     * 第一层的一个方案：明示的附魔（种类）+ 内置等级总和（III 阶的总和）。
     */
    public record Candidate(String first, String second, int builtIn) {
        public static final Codec<Candidate> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("first").forGetter(Candidate::first),
                Codec.STRING.fieldOf("second").forGetter(Candidate::second),
                Codec.INT.fieldOf("built_in").forGetter(Candidate::builtIn)
        ).apply(i, Candidate::new));
    }

    /** 一条附魔：注册名 + 当前等级。 */
    public record Entry(String enchantment, int level) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("enchantment").forGetter(Entry::enchantment),
                Codec.INT.fieldOf("level").forGetter(Entry::level)
        ).apply(i, Entry::new));
    }

    /**
     * 第二层的一条成长路线。
     *
     * @param tier  当前阶级 1–3
     * @param sum   当前等级总和
     * @param entries 当前等级分配，各条加起来 = sum
     */
    public record Option(int tier, int sum, List<Entry> entries) {
        public static final Codec<Option> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("tier").forGetter(Option::tier),
                Codec.INT.fieldOf("sum").forGetter(Option::sum),
                Entry.CODEC.listOf().fieldOf("entries").forGetter(Option::entries)
        ).apply(i, Option::new));

        public Option with(int newTier, int newSum, List<Entry> newEntries) {
            return new Option(newTier, newSum, newEntries);
        }
    }

    public static final Codec<EnchantPlan> CODEC = RecordCodecBuilder.create(i -> i.group(
            Candidate.CODEC.listOf().fieldOf("candidates").forGetter(EnchantPlan::candidates),
            Codec.INT.fieldOf("chosen").forGetter(EnchantPlan::chosen),
            Option.CODEC.listOf().fieldOf("options").forGetter(EnchantPlan::options)
    ).apply(i, EnchantPlan::new));

    /** 是不是已经进了第二层。 */
    public boolean hasChosen() {
        return this.chosen >= 0 && !this.options.isEmpty();
    }

    /** 当前选中方案的内置总和；没选时返回 0。 */
    public int builtIn() {
        if (this.chosen < 0 || this.chosen >= this.candidates.size()) {
            return 0;
        }
        return this.candidates.get(this.chosen).builtIn();
    }
}
