package com.example.enchantmentresistance.menu;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 附魔台的容器：0–3 是附魔四格，4 是制书输入，5 是制书产物。
 * 内容一变就把方块实体标脏，保证存档。
 */
public class EnchantSlots extends SimpleContainer {

    private final BlockEntity holder;

    public EnchantSlots(BlockEntity holder) {
        this(holder, 4);
    }

    public EnchantSlots(BlockEntity holder, int size) {
        super(size);
        this.holder = holder;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        this.holder.setChanged();
    }
}
