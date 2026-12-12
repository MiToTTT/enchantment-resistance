package com.example.enchantmentresistance.menu;

import net.minecraft.world.SimpleContainer;

/**
 * 附魔台方块实体上的六格物品栏（附魔四格 + 制书两格）。
 *
 * <p>由 {@code EnchantingTableBlockEntityMixin} 实现；菜单通过它拿到真正存盘的那份容器，
 * 而不是每次开界面新建一个。
 */
public interface EnchantTableStorage {

    SimpleContainer enchantmentResistance$slots();
}
