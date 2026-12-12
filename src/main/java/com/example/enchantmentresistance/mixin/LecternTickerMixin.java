package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.ritual.LecternBoard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 给原版讲台补一个服务端 tick。
 *
 * <p>仪式进行期间讲台区块会被强制加载；接单人在线时到点直接结算，离线时留给打开讲台补算。
 */
@Mixin(LecternBlock.class)
public abstract class LecternTickerMixin {

    @SuppressWarnings("unused")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof LecternBoard board) {
                board.enchantmentResistance$tickPending(server, pos);
            }
        };
    }
}
