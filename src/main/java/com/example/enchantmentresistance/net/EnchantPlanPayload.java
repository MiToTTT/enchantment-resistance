package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import com.example.enchantmentresistance.enchant.EnchantPlan;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务端 → 客机：当前玩家在附魔台上的那份方案。
 *
 * <p>方案只存在服务端的 {@code EnchantPlans} 里，客机不知道也改不了。方案生成、
 * 选方案、升阶、确认清除之后，服务端都会把「当前这份」（可能是 {@code null}）
 * 整份推过来；客机只拿它画界面。
 */
public record EnchantPlanPayload(EnchantPlan plan) implements CustomPacketPayload {

    public static final Type<EnchantPlanPayload> TYPE = new Type<>(EnchantmentResistance.id("enchant_plan"));

    /** 方案再长也不会超过这个数；超了说明包坏了，直接拒绝解。 */
    private static final int MAX_ELEMENTS = 64;

    public static final StreamCodec<FriendlyByteBuf, EnchantPlanPayload> CODEC = StreamCodec.of(
            EnchantPlanPayload::write,
            EnchantPlanPayload::read);

    private static void write(FriendlyByteBuf buf, EnchantPlanPayload payload) {
        EnchantPlan plan = payload.plan();
        buf.writeBoolean(plan != null);
        if (plan == null) {
            return;
        }
        buf.writeVarInt(plan.candidates().size());
        for (EnchantPlan.Candidate candidate : plan.candidates()) {
            buf.writeUtf(candidate.first());
            buf.writeUtf(candidate.second());
            buf.writeVarInt(candidate.builtIn());
        }
        buf.writeVarInt(plan.chosen());
        buf.writeVarInt(plan.options().size());
        for (EnchantPlan.Option option : plan.options()) {
            buf.writeVarInt(option.tier());
            buf.writeVarInt(option.sum());
            buf.writeVarInt(option.entries().size());
            for (EnchantPlan.Entry entry : option.entries()) {
                buf.writeUtf(entry.enchantment());
                buf.writeVarInt(entry.level());
            }
        }
    }

    private static EnchantPlanPayload read(FriendlyByteBuf buf) {
        if (!buf.readBoolean()) {
            return new EnchantPlanPayload(null);
        }
        int candidateCount = readCount(buf);
        List<EnchantPlan.Candidate> candidates = new ArrayList<>(candidateCount);
        for (int i = 0; i < candidateCount; i++) {
            candidates.add(new EnchantPlan.Candidate(buf.readUtf(), buf.readUtf(), buf.readVarInt()));
        }
        int chosen = buf.readVarInt();
        int optionCount = readCount(buf);
        List<EnchantPlan.Option> options = new ArrayList<>(optionCount);
        for (int i = 0; i < optionCount; i++) {
            int tier = buf.readVarInt();
            int sum = buf.readVarInt();
            int entryCount = readCount(buf);
            List<EnchantPlan.Entry> entries = new ArrayList<>(entryCount);
            for (int e = 0; e < entryCount; e++) {
                entries.add(new EnchantPlan.Entry(buf.readUtf(), buf.readVarInt()));
            }
            options.add(new EnchantPlan.Option(tier, sum, entries));
        }
        return new EnchantPlanPayload(new EnchantPlan(candidates, chosen, options));
    }

    private static int readCount(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_ELEMENTS) {
            throw new IllegalArgumentException("附魔方案的列表长度不合法: " + count);
        }
        return count;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
