package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.menu.LecternMenuPos;
import com.example.enchantmentresistance.ritual.LecternLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让讲台菜单记住自己的坐标，并接管「建立图书馆」按钮（自定义 id 100）。
 *
 * <p>坐标不靠自定义网络包：多加四个数据槽（x、y、z、是否已写），
 * 服务端建立菜单时写进去，原版容器数据同步就会把它们带到客机。
 */
@Mixin(LecternMenu.class)
public class LecternMenuMixin implements LecternMenuPos {

    @Unique
    private final SimpleContainerData enchantmentResistance$posData = new SimpleContainerData(4);

    @Inject(method = "<init>(ILnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;)V",
            at = @At("TAIL"))
    private void enchantmentResistance$addPosData(int id, Container container, ContainerData data, CallbackInfo ci) {
        ((AbstractContainerMenuAccessor) (Object) this).enchantmentResistance$addDataSlots(this.enchantmentResistance$posData);
    }

    @Override
    public void enchantmentResistance$setPos(BlockPos pos) {
        if (pos == null) {
            return;
        }
        this.enchantmentResistance$posData.set(0, pos.getX());
        this.enchantmentResistance$posData.set(1, pos.getY());
        this.enchantmentResistance$posData.set(2, pos.getZ());
        this.enchantmentResistance$posData.set(3, 1);
    }

    @Override
    public BlockPos enchantmentResistance$getPos() {
        if (this.enchantmentResistance$posData.get(3) == 0) {
            return null;
        }
        return new BlockPos(this.enchantmentResistance$posData.get(0), this.enchantmentResistance$posData.get(1),
                this.enchantmentResistance$posData.get(2));
    }

    @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
    private void enchantmentResistance$registerLibrary(Player player, int id, CallbackInfoReturnable<Boolean> cir) {
        if (id != LecternMenuPos.BUTTON_REGISTER_LIBRARY) {
            return;
        }
        if (!(player.level() instanceof ServerLevel server)) {
            cir.setReturnValue(false);
            return;
        }
        BlockPos pos = enchantmentResistance$getPos();
        if (pos == null) {
            cir.setReturnValue(false);
            return;
        }
        if (server.getBlockEntity(pos) instanceof LecternLibrary library) {
            library.enchantmentResistance$register(server, pos);
            cir.setReturnValue(true);
            return;
        }
        cir.setReturnValue(false);
    }
}
