package com.example.enchantmentresistance.ritual;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * 讲台上的图书馆状态，由 {@code LecternBlockEntityMixin} 实现。
 */
public interface LecternLibrary {

    boolean enchantmentResistance$registered();

    int enchantmentResistance$level();

    long enchantmentResistance$accumulated();

    int enchantmentResistance$shelves();

    /** 上次「建立图书馆」是不是因为范围内已有而失败。 */
    boolean enchantmentResistance$registerFailed();

    /** 上次看的是不是委托板（页面记忆，服务端存盘）。 */
    void enchantmentResistance$setBoardPage(boolean boardPage);

    /** 服务端：数书架、按时间推进一次，并同步给客机。 */
    void enchantmentResistance$tickAndSync(ServerLevel level, BlockPos pos);

    /** 服务端：尝试建立图书馆。 */
    void enchantmentResistance$register(ServerLevel level, BlockPos pos);

    /** 调试：把还在等的委托立刻推进到可结算。 */
    void enchantmentResistance$resolveNow(ServerLevel level, BlockPos pos);

    /** 调试：直接把图书馆知识等级设成 level（1–5）。 */
    void enchantmentResistance$setKnowledge(ServerLevel level, BlockPos pos, int knowledgeLevel);

    /** Debug: rewind this library's timer by days to simulate accumulation. */
    void enchantmentResistance$skipDays(ServerLevel level, BlockPos pos, int days);
}
