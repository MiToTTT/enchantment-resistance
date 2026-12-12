package com.example.enchantmentresistance.mixin;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 取到 protected 的 {@code addDataSlots}，给讲台菜单追加自定义数据槽。
 */
@Mixin(AbstractContainerMenu.class)
public interface AbstractContainerMenuAccessor {

    @Invoker("addDataSlots")
    void enchantmentResistance$addDataSlots(ContainerData data);
}
