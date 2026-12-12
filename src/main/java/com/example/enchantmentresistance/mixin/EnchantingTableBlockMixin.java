package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.menu.EnchantTableMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;



import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;

import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把附魔台的菜单换成我们自己的四槽版本。
 *
 * <p>只换菜单提供者，方块本身、书架检测、渲染都照原版走。顺手补上打开界面的音效——
 * 26.2 的附魔台本身没有这个声音。
 */
@Mixin(EnchantingTableBlock.class)
public class EnchantingTableBlockMixin {

    @Inject(method = "getMenuProvider", at = @At("RETURN"), cancellable = true)
    private void enchantmentResistance$useOwnMenu(BlockState state, Level level, BlockPos pos,
                                    CallbackInfoReturnable<MenuProvider> cir) {
        MenuProvider original = cir.getReturnValue();
        Component title = original == null
                ? Component.translatable("container.enchant")
                : original.getDisplayName();
        cir.setReturnValue(new SimpleMenuProvider(
                (id, inventory, player) -> new EnchantTableMenu(
                        id, inventory, ContainerLevelAccess.create(level, pos)),
                title
        ));
    }

}
