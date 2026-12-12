package com.example.enchantmentresistance.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * 附魔台上的制书生产状态（存在方块实体里）。
 */
public interface EnchantTableProduction extends ForcedChunkOwner {

    /** 正在生产（产品还没进输出格）。 */
    boolean enchantmentResistance$producing();

    /** 进度 0–1000。 */
    int enchantmentResistance$progress();

    /** 产物对应的书 id（工作台条目），没有就是空串。 */
    String enchantmentResistance$productKey();

    /** Current error rate of the crafting site (0-96). */
    int enchantmentResistance$errorRate();

    void enchantmentResistance$start(ServerLevel level, BlockPos pos, String productKey, int totalTicks);

    /** 方块实体被移除时结束生产并释放本任务持有的区块租约。 */
    void enchantmentResistance$onRemoved(ServerLevel level, BlockPos pos);

    /** 同区块租约所有权转移时，把持久化所有权标记交给仍在生产的方块实体。 */
    void enchantmentResistance$setForcedChunkOwner(boolean owner);


    /** 调试：把当前生产直接推满，下一 tick 出产物。 */
    void enchantmentResistance$finishNow();

    /** 每 tick 推进；完成时把产物放进输出格。 */
    void enchantmentResistance$tick(ServerLevel level, BlockPos pos);
}
