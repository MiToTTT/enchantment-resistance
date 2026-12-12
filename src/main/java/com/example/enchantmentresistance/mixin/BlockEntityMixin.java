package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.menu.EnchantTableProduction;
import com.example.enchantmentresistance.menu.EnchantTableStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拆附魔台时把方块实体里存的六格东西掉出来（生产中按规则不掉落）。
 *
 * <p>{@code preRemoveSideEffects} 声明在 BlockEntity 上，所以这里挂在父类，
 * 再按实际类型挑出附魔台。
 */
@Mixin(BlockEntity.class)
public class BlockEntityMixin {

    @Inject(method = "preRemoveSideEffects", at = @At("HEAD"))
    private void enchantmentResistance$dropTableContents(BlockPos pos, BlockState state, CallbackInfo ci) {
        if ((Object) this instanceof com.example.enchantmentresistance.ritual.LecternLibrary lectern) {
            // 讲台被拆：掉出 9 格物品栏，并释放它占的图书馆名额
            if (((BlockEntity) (Object) this).getLevel() instanceof ServerLevel server) {
                if ((Object) this instanceof com.example.enchantmentresistance.ritual.LecternBoard board) {
                    board.enchantmentResistance$releaseForcedChunk(server, pos);
                }
                var container = ((com.example.enchantmentresistance.menu.LecternInventory) this).enchantmentResistance$inventory();
                for (int i = 0; i < container.getContainerSize(); i++) {
                    ItemStack stack = container.getItem(i);
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 0.5,
                                pos.getZ() + 0.5, stack);
                        container.setItem(i, ItemStack.EMPTY);
                    }
                }
                if (lectern.enchantmentResistance$registered()) {
                    com.example.enchantmentresistance.ritual.LibraryRegistries.of(server)
                            .removeAt(pos.getX(), pos.getZ());
                    com.example.enchantmentresistance.ritual.LibraryRegistries.markDirty(server);
                }
            }
            return;
        }
        if (!((Object) this instanceof EnchantingTableBlockEntity)
                || !((Object) this instanceof EnchantTableStorage storage)
                || !((Object) this instanceof EnchantTableProduction production)) {
            return;
        }
        Level level = ((BlockEntity) (Object) this).getLevel();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        // 生产不可中断：拆除时仍不掉出输入/产物，但必须释放本任务持有的强制加载。
        if (production.enchantmentResistance$producing()) {
            production.enchantmentResistance$onRemoved(server, pos);
            return;
        }
        var container = storage.enchantmentResistance$slots();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5,
                        pos.getZ() + 0.5, stack);
                container.setItem(i, ItemStack.EMPTY);
            }
        }
        container.setChanged();
    }
}
