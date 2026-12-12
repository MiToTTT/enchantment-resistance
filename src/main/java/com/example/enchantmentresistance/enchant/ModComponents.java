package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.EnchantmentResistance;
import com.example.enchantmentresistance.item.KnowledgeData;
import com.example.enchantmentresistance.item.Transcendence;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

import java.util.Map;

/**
 * 模组用到的数据组件。
 *
 * <p>{@link #ENCHANT_PLAN} 是历史遗留：附魔方案现在存在世界级的
 * {@link EnchantPlans} 里，不再读写这个组件。保留注册只是为了旧存档里
 * 已经带了这个组件的物品还能正常解码——未知组件 id 会让整件物品解码失败，
 * 而玩家的物品栏里可能还留着当年带方案的装备。
 */
public final class ModComponents {

    public static final DataComponentType<EnchantPlan> ENCHANT_PLAN = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            EnchantmentResistance.id("enchant_plan"),
            DataComponentType.<EnchantPlan>builder()
                    .persistent(EnchantPlan.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(EnchantPlan.CODEC))
                    .build());

    /** 智识之书上的词条（错误知识 / +1 / 突破）。 */
    public static final DataComponentType<KnowledgeData> KNOWLEDGE_DATA = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            EnchantmentResistance.id("knowledge_data"),
            DataComponentType.<KnowledgeData>builder()
                    .persistent(KnowledgeData.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(KnowledgeData.CODEC))
                    .build());

    /** 物品上的「超越！」属性。 */
    public static final DataComponentType<Transcendence> TRANSCENDENCE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            EnchantmentResistance.id("transcendence"),
            DataComponentType.<Transcendence>builder()
                    .persistent(Transcendence.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(Transcendence.CODEC))
                    .build());

    /**
     * 突破（Limit Break）留在物品上的隐形上限表：附魔注册名 → 最高可到的等级。
     *
     * <p>提示里只显示「突破」两个字，具体数字不显示；铁砧合成时按它放宽原版等级上限。
     */
    public static final DataComponentType<LimitBreak> LIMIT_BREAK = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            EnchantmentResistance.id("limit_break"),
            DataComponentType.<LimitBreak>builder()
                    .persistent(LimitBreak.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(LimitBreak.CODEC))
                    .build());

    /**
     * 仪式做出的、带突破等级的附魔书：只有这种书的突破上限能传给装备。
     *
     * <p>普通书（包括附魔台做的）不带这个标记，铁砧不会把它们的上限传出去。
     */
    public static final DataComponentType<Boolean> RITUAL_BREAK = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            EnchantmentResistance.id("ritual_break"),
            DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    private ModComponents() {
    }

    public static void register() {
        // 静态初始化即注册。
        EnchantmentResistance.LOGGER.info("enchantment_resistance: components {}, {}, {}, {}, {}", ENCHANT_PLAN,
                KNOWLEDGE_DATA, TRANSCENDENCE, LIMIT_BREAK, RITUAL_BREAK);
    }
}
