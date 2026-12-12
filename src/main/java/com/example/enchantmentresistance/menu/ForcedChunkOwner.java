package com.example.enchantmentresistance.menu;

/**
 * 持有区块强制加载租约的方块实体。
 *
 * <p>租约所有权在同一 chunk 的多个任务之间转移时，靠这个接口把持久化标记交给下一个任务。
 */
public interface ForcedChunkOwner {

    void enchantmentResistance$setForcedChunkOwner(boolean owner);
}
