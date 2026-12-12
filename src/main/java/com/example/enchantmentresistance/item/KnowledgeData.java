package com.example.enchantmentresistance.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/**
 * 智识之书上带的词条数据。
 *
 * @param errorLevel    错误知识等级 0–4（感叹号数量）
 * @param boosts        某附魔等级 +1 的词条（存附魔注册名，同名取最高）
 * @param breakthroughs 突破词条：某附魔 + 写在书里的隐藏上限
 */
public record KnowledgeData(int errorLevel, List<String> boosts, List<Breakthrough> breakthroughs) {

    /** 一条突破词条。 */
    public record Breakthrough(String enchantment, int maxLevel) {
        public static final Codec<Breakthrough> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("enchantment").forGetter(Breakthrough::enchantment),
                Codec.INT.fieldOf("max_level").forGetter(Breakthrough::maxLevel)
        ).apply(i, Breakthrough::new));
    }

    public static final Codec<KnowledgeData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("error_level").forGetter(KnowledgeData::errorLevel),
            Codec.STRING.listOf().fieldOf("boosts").forGetter(KnowledgeData::boosts),
            Breakthrough.CODEC.listOf().fieldOf("breakthroughs").forGetter(KnowledgeData::breakthroughs)
    ).apply(i, KnowledgeData::new));

    /** 干净的书：没有词条。 */
    public static final KnowledgeData CLEAN = new KnowledgeData(0, List.of(), List.of());

    public KnowledgeData withError(int level) {
        return new KnowledgeData(level, this.boosts, this.breakthroughs);
    }

    public KnowledgeData withBoosts(List<String> newBoosts) {
        return new KnowledgeData(this.errorLevel, newBoosts, this.breakthroughs);
    }

    public KnowledgeData withBreakthroughs(List<Breakthrough> newBreakthroughs) {
        return new KnowledgeData(this.errorLevel, this.boosts, newBreakthroughs);
    }
}
