package com.example.enchantmentresistance.menu;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * 委托板菜单：讲台自己的 9 格物品栏（提交祭品、放成品）+ 玩家物品栏。
 */
public class BoardMenu extends AbstractContainerMenu {

    public static final int SLOTS = 9;

    /** 面板底部到玩家背包第一行之间的空隙。 */
    public static final int INVENTORY_Y = 205;

    private final Container container;
    private final ContainerLevelAccess access;
    private final BlockPos pos;

    /** 客机端：MenuType 用这个构造。 */
    public BoardMenu(int id, Inventory playerInventory) {
        this(id, playerInventory, new SimpleContainer(SLOTS), ContainerLevelAccess.NULL, BlockPos.ZERO);
    }

    public BoardMenu(int id, Inventory playerInventory, Container container,
                     ContainerLevelAccess access, BlockPos pos) {
        super(ModMenus.BOARD, id);
        this.container = container;
        this.access = access;
        this.pos = pos;
        container.startOpen(playerInventory.player);
        for (int i = 0; i < SLOTS; i++) {
            addSlot(new Slot(container, i, 12 + i * 18, 175));
        }

        // 玩家物品栏（3 行 + 快捷栏），放在面板下方
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9,
                        57 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 57 + col * 18, INVENTORY_Y + 58));
        }
    }

    public Container container() {
        return this.container;
    }

    public BlockPos pos() {
        return this.pos;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            if (!this.moveItemStackTo(stack, SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, 0, SLOTS, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, Blocks.LECTERN);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }
}
