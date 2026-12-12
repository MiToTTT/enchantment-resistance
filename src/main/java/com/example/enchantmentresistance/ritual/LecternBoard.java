package com.example.enchantmentresistance.ritual;

/**
 * 委托板的数据（由讲台方块实体实现）。
 */
public interface LecternBoard {

    /** 第 i 行的产物文字；空串表示这一行没有委托。 */
    String enchantmentResistance$rowResult(int row);

    /** 第 i 行的所需材料文字。 */
    String enchantmentResistance$rowNeed(int row);

    /** 第 i 行的仪式档位（1–3）。 */
    int enchantmentResistance$rowTier(int row);

    /** 第 i 行的成本编码（测试/调试用）。 */
    String enchantmentResistance$rowCost(int row);

    /** 第 i 条仪式记录（0–4，空串表示没有）。 */
    String enchantmentResistance$record(int index);

    /** 第 i 行的天气关系编码（「亲和|畏惧」，可空）。 */
    String enchantmentResistance$rowWeather(int row);

    /** 测试/调试：立刻补一条委托（正常是每 2 天一条）。 */
    void enchantmentResistance$debugFill();

    /** 拒绝一条委托：腾出位置，缓存那条顶上。 */
    boolean enchantmentResistance$reject(int row);

    /** 重做第 index 条仪式记录。 */
    boolean enchantmentResistance$redo(net.minecraft.server.level.ServerPlayer player, int index);

    /** 记录的重做状态：0 可重做 / 1 过于昂贵 / 2 不可再演。 */
    int enchantmentResistance$recordStatus(int index);

    /** 正在进行的委托：完成时刻（0 表示没有）。 */
    long enchantmentResistance$pendingFinish();

    /** 正在进行的委托条数（最多 3）。 */
    int enchantmentResistance$pendingCount();

    /** 正在进行的委托：产物文字。 */
    String enchantmentResistance$pendingResult();

    /** 客机点「委托」：交材料、开始计时。 */
    boolean enchantmentResistance$accept(net.minecraft.server.level.ServerPlayer player, int row);

    /** 服务端每个 tick 调用：到点直接结算（接单人在线时）。 */
    void enchantmentResistance$tickPending(net.minecraft.server.level.ServerLevel level,
                                           net.minecraft.core.BlockPos pos);

    /** 讲台被拆时释放仪式期间持有的区块强制加载租约。 */
    void enchantmentResistance$releaseForcedChunk(net.minecraft.server.level.ServerLevel level,
                                                  net.minecraft.core.BlockPos pos);
}
