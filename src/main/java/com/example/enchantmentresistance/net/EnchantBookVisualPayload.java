package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 服务端 → 客机：附魔台上那本实体书的显示状态（是否显示 / 是否摊开 / 是否合上）。
 *
 * <p>方块实体本身没有「有没有书」的数据，渲染器无条件画书。这里由服务端
 * 按附魔台的物品栏/生产状态算好，推给附近玩家，客机渲染器照着画。
 */
public record EnchantBookVisualPayload(BlockPos pos, boolean visible, boolean open,
                                       boolean closed) implements CustomPacketPayload {

    public static final Type<EnchantBookVisualPayload> TYPE =
            new Type<>(EnchantmentResistance.id("enchant_book_visual"));

    public static final StreamCodec<FriendlyByteBuf, EnchantBookVisualPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeBlockPos(payload.pos());
                        buf.writeBoolean(payload.visible());
                        buf.writeBoolean(payload.open());
                        buf.writeBoolean(payload.closed());
                    },
                    buf -> new EnchantBookVisualPayload(buf.readBlockPos(), buf.readBoolean(),
                            buf.readBoolean(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
