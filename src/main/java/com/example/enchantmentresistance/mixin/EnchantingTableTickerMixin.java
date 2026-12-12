package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.menu.EnchantTableProduction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 原版附魔台只在客机端拿 ticker 做翻书动画；这里给服务端补一个，用来推进制书。
 */
@Mixin(EnchantingTableBlock.class)
public class EnchantingTableTickerMixin {

    @Inject(method = "getTicker", at = @At("RETURN"), cancellable = true)
    private static <T extends BlockEntity> void enchantmentResistance$serverTicker(
            Level level, BlockState state, BlockEntityType<T> type,
            CallbackInfoReturnable<BlockEntityTicker<T>> cir) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        cir.setReturnValue((lvl, pos, st, be) -> {
            if (be instanceof EnchantTableProduction production) {
                production.enchantmentResistance$tick(server, pos);
            }
        });
    }
}
