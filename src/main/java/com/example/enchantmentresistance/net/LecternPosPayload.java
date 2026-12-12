package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 服务端 → 客机：刚打开的讲台坐标。
 *
 * <p>讲台菜单的坐标靠容器数据同步不保险，这里补一条显式的包，委托板才知道自己属于哪座讲台。
 */
public record LecternPosPayload(BlockPos pos, boolean boardPage) implements CustomPacketPayload {

    public static final Type<LecternPosPayload> TYPE = new Type<>(EnchantmentResistance.id("lectern_pos"));

    public static final StreamCodec<FriendlyByteBuf, LecternPosPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBlockPos(payload.pos());
                buf.writeBoolean(payload.boardPage());
            },
            buf -> new LecternPosPayload(buf.readBlockPos(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
