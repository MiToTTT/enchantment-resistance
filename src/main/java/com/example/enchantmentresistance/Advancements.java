package com.example.enchantmentresistance;

import net.minecraft.server.level.ServerPlayer;

/**
 * 成就发放。成就 JSON 的 criteria 统一用 "code"（minecraft:impossible 或物品触发）。
 */
public final class Advancements {

    private Advancements() {
    }

    public static void award(ServerPlayer player, String path) {
        awardCriterion(player, path, "code");
    }

    /** 多条件成就：只点亮其中一个条件（比如「营养均衡」的每种书）。 */
    public static void awardCriterion(ServerPlayer player, String path, String criterion) {
        var server = player.level().getServer();
        if (server == null) {
            return;
        }
        var holder = server.getAdvancements().get(EnchantmentResistance.id(path));
        if (holder != null) {
            player.getAdvancements().award(holder, criterion);
        }
    }
}
