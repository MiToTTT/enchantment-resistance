package com.example.enchantmentresistance.client.mixin;

import com.example.enchantmentresistance.client.BoardMemory;
import com.example.enchantmentresistance.client.screen.LibraryBoardScreen;
import com.example.enchantmentresistance.menu.LecternMenuPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 讲台界面右上角的「委托」按钮，以及「上次看哪一页，下次还开哪一页」。
 *
 * <p>用原版文字按钮而不是图标：自定义图标要往 GUI 图集里注册 sprite，
 * 缺了就会画成紫黑块。
 */
@Mixin(LecternScreen.class)
public abstract class LecternScreenMixin {

    @Inject(method = "createMenuControls", at = @At("TAIL"))
    private void enchantmentResistance$addBoardButton(CallbackInfo ci) {
        LecternScreen self = (LecternScreen) (Object) this;
        ((ScreenAccessor) this).enchantmentResistance$addRenderableWidget(Button.builder(
                        Component.translatable("gui.enchantment_resistance.board"),
                        button -> {
                            BlockPos pos = enchantmentResistance$posOrLast();
                            if (pos == null) {
                                return;
                            }
                            BoardMemory.remember(pos, BoardMemory.Page.BOARD);
                            BoardMemory.setLastPos(pos);
                            Minecraft minecraft = Minecraft.getInstance();
                            // 先关掉讲台界面（发关闭包），再让服务端开委托板菜单，避免关错菜单
                            minecraft.setScreenAndShow(null);
                            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                                    new com.example.enchantmentresistance.net.OpenBoardPayload(pos));
                        })
                .bounds(self.width / 2 + 96 + 4, self.height / 2 - 96 + 4, 30, 16)
                .build());
    }

    private BlockPos enchantmentResistance$posOrLast() {
        BlockPos pos = enchantmentResistance$pos();
        return pos != null ? pos : BoardMemory.lastPos();
    }

    private BlockPos enchantmentResistance$pos() {
        LecternScreen self = (LecternScreen) (Object) this;
        Object menu = self.getMenu();
        if (menu instanceof LecternMenuPos holder) {
            return holder.enchantmentResistance$getPos();
        }
        return null;
    }
}
