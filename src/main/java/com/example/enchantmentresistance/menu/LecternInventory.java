package com.example.enchantmentresistance.menu;

import net.minecraft.world.Container;

/**
 * 讲台自己的物品栏（委托板底部那 9 格）。
 *
 * <p>提交祭品就是往这里放东西；成品和失败产物也落在这一栏里，等玩家取走。
 */
public interface LecternInventory {

    Container enchantmentResistance$inventory();
}
