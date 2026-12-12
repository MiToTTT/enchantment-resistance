package com.example.enchantmentresistance.menu;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/**
 * 菜单类型注册。
 */
public final class ModMenus {

    public static final MenuType<EnchantTableMenu> ENCHANT_TABLE =
            Registry.register(
                    BuiltInRegistries.MENU,
                    EnchantmentResistance.id("enchant_table"),
                    new MenuType<>(EnchantTableMenu::new, FeatureFlags.VANILLA_SET)
            );

    public static final MenuType<BoardMenu> BOARD =
            Registry.register(
                    BuiltInRegistries.MENU,
                    EnchantmentResistance.id("board"),
                    new MenuType<>(BoardMenu::new, FeatureFlags.VANILLA_SET)
            );

    private ModMenus() {
    }

    public static void register() {
        // 静态字段初始化即注册；这里只是给初始化流程一个落脚点。
        EnchantmentResistance.LOGGER.info("enchantment_resistance: menu type {}", ENCHANT_TABLE);
    }
}
