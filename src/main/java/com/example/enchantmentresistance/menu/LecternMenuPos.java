package com.example.enchantmentresistance.menu;

import net.minecraft.core.BlockPos;

/**
 * 让菜单能报出「这个菜单属于哪一座讲台」。
 *
 * <p>vanilla 的 {@code LecternMenu} 只拿到了容器，没拿坐标；客户端要靠坐标记住
 * 「上次打开的是哪一页」，所以由 {@code LecternMenuMixin} 实现这个接口补上。
 *
 * <p>注意：它不能放在 mixin 包里——那里的类不允许被直接引用。
 */
public interface LecternMenuPos {

    /** 自定义按钮：建立图书馆。原版讲台按钮用 1–99。 */
    int BUTTON_REGISTER_LIBRARY = 100;

    void enchantmentResistance$setPos(BlockPos pos);

    BlockPos enchantmentResistance$getPos();
}
