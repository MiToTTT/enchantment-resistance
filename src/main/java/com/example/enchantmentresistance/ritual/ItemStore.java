package com.example.enchantmentresistance.ritual;

import java.util.HashMap;
import java.util.Map;

/**
 * 物品栏的抽象。
 *
 * <p>仪式只关心「有没有这么多、扣掉、放进来」，所以先抽象成 id + 数量。
 * 接进游戏时写一个包 {@code PlayerInventory} 的实现即可。
 */
public interface ItemStore {

    int count(String itemId);

    /** 数量不够时返回 false，且不改动任何东西。 */
    boolean remove(String itemId, int amount);

    void add(String itemId, int amount);

    /** 测试用：一个纯内存的物品袋。 */
    final class Simple implements ItemStore {

        private final Map<String, Integer> counts = new HashMap<>();

        @Override
        public int count(String itemId) {
            return counts.getOrDefault(itemId, 0);
        }

        @Override
        public boolean remove(String itemId, int amount) {
            if (amount <= 0) {
                return true;
            }
            int have = count(itemId);
            if (have < amount) {
                return false;
            }
            int left = have - amount;
            if (left == 0) {
                counts.remove(itemId);
            } else {
                counts.put(itemId, left);
            }
            return true;
        }

        @Override
        public void add(String itemId, int amount) {
            if (amount <= 0) {
                return;
            }
            counts.put(itemId, count(itemId) + amount);
        }

        public Map<String, Integer> snapshot() {
            return Map.copyOf(counts);
        }
    }
}
