package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.ritual.LecternLibrary;
import com.example.enchantmentresistance.ritual.LibraryRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 玩家拆讲台时立刻释放图书馆名额。
 *
 * <p>{@code preRemoveSideEffects} 在方块状态被替换时才会走，玩家挖掘的时序
 * 不一定落在那条路上；这里在破坏动作发生时直接处理，双保险。
 */
@Mixin(Block.class)
public class BlockBreakMixin {

    @Inject(method = "playerWillDestroy", at = @At("HEAD"))
    private void enchantmentResistance$releaseLecternLibrary(Level level, BlockPos pos, BlockState state,
                                               Player player, CallbackInfoReturnable<Boolean> callback) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (!((Object) this instanceof net.minecraft.world.level.block.LecternBlock)) {
            return;
        }
        if (server.getBlockEntity(pos) instanceof LecternLibrary lectern
                && lectern.enchantmentResistance$registered()) {
            LibraryRegistries.of(server).removeAt(pos.getX(), pos.getZ());
            LibraryRegistries.markDirty(server);
        }
        // 附魔台：玩家挖掘也兜底释放制书租约（preRemoveSideEffects 之外的保险）
        if (server.getBlockEntity(pos)
                instanceof com.example.enchantmentresistance.menu.EnchantTableProduction production
                && production.enchantmentResistance$producing()) {
            production.enchantmentResistance$onRemoved(server, pos);
        }
    }
}
