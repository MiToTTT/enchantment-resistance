package com.example.enchantmentresistance.menu;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * 只能放指定物品的槽，可选地只在某个模式下生效。
 */
public class RestrictedSlot extends Slot {

    private final Predicate<ItemStack> accepts;
    private final BooleanSupplier active;
    private final BooleanSupplier canPickup;
    private final int maxStack;

    public RestrictedSlot(Container container, int index, int x, int y, Predicate<ItemStack> accepts) {
        this(container, index, x, y, accepts, () -> true, () -> true, 64);
    }

    public RestrictedSlot(Container container, int index, int x, int y, Predicate<ItemStack> accepts,
                          BooleanSupplier active) {
        this(container, index, x, y, accepts, active, () -> true, 64);
    }

    public RestrictedSlot(Container container, int index, int x, int y, Predicate<ItemStack> accepts,
                          BooleanSupplier active, BooleanSupplier canPickup) {
        this(container, index, x, y, accepts, active, canPickup, 64);
    }

    public RestrictedSlot(Container container, int index, int x, int y, Predicate<ItemStack> accepts,
                          BooleanSupplier active, BooleanSupplier canPickup, int maxStack) {
        super(container, index, x, y);
        this.accepts = accepts;
        this.active = active;
        this.canPickup = canPickup;
        this.maxStack = maxStack;
    }

    @Override
    public int getMaxStackSize() {
        return this.maxStack;
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return Math.min(this.maxStack, super.getMaxStackSize(stack));
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        // 不在当前页的槽也不许塞东西（含 shift 快速移动）
        return this.active.getAsBoolean() && this.accepts.test(stack);
    }

    @Override
    public boolean isActive() {
        return this.active.getAsBoolean();
    }

    @Override
    public boolean mayPickup(net.minecraft.world.entity.player.Player player) {
        return this.canPickup.getAsBoolean();
    }
}
