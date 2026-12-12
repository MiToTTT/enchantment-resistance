package com.example.enchantmentresistance.ritual;

/**
 * 村庄知识等级：规模达标后按时间积累。
 *
 * <p>升级需要的积累时长：I→II 1 天、II→III 2 天、III→IV 3 天、IV→V 4 天。
 *
 * <p>书架被拆掉时会掉级吗？企划没写。这里的处理是**只冻结、不掉级**——
 * 进度停在原地，书架补回来继续走。掉级会让玩家拆错一个方块就前功尽弃，
 * 太脆了。
 */
public final class VillageKnowledge {

    /** 每级升级需要的天数，下标 = 当前等级 - 1。 */
    public static final int[] DAYS_TO_NEXT = {1, 2, 3, 4};

    private int level;
    private long accumulatedTicks;
    private long lastTick;

    public VillageKnowledge(int level, long now) {
        this.level = Math.max(0, Math.min(5, level));
        this.accumulatedTicks = 0;
        this.lastTick = now;
    }

    /** 新建一座图书馆：从 I 级开始。 */
    public static VillageKnowledge fresh(long now) {
        return new VillageKnowledge(1, now);
    }

    public int level() {
        return level;
    }

    public long lastTick() {
        return lastTick;
    }

    /** 读档：把存下来的三个数还原成一份知识状态。 */
    public static VillageKnowledge of(int level, long accumulatedTicks, long lastTick) {
        VillageKnowledge knowledge = new VillageKnowledge(level, lastTick);
        knowledge.accumulatedTicks = Math.max(0, accumulatedTicks);
        return knowledge;
    }

    public long accumulatedTicks() {
        return accumulatedTicks;
    }

    /** 当前这一级已经积累的天数（带小数）。 */
    public float accumulatedDays() {
        return (float) accumulatedTicks / CommissionBoard.DAY_TICKS;
    }

    /** 升下一级还需要多少刻；满级返回 0。 */
    public long remainingTicks() {
        if (level >= 5) {
            return 0;
        }
        long need = (long) DAYS_TO_NEXT[level - 1] * CommissionBoard.DAY_TICKS;
        return Math.max(0, need - accumulatedTicks);
    }

    /** 升级进度 0–1。 */
    public float progress() {
        if (level >= 5) {
            return 1f;
        }
        long need = (long) DAYS_TO_NEXT[level - 1] * CommissionBoard.DAY_TICKS;
        return Math.min(1f, (float) accumulatedTicks / need);
    }

    /**
     * 把时间推进到 now。
     *
     * @param shelfCount 当前书架数
     */
    public void advanceTo(long now, int shelfCount) {
        long delta = now - lastTick;
        if (delta <= 0) {
            return;
        }
        lastTick = now;

        // 书架撑不起当前等级：冻结积累，但不掉级
        if (LibraryScale.levelFor(shelfCount) < level + 1 && level < 5) {
            return;
        }
        if (level >= 5) {
            accumulatedTicks = 0;
            return;
        }

        accumulatedTicks += delta;
        long need = (long) DAYS_TO_NEXT[level - 1] * CommissionBoard.DAY_TICKS;

        while (level < 5 && accumulatedTicks >= need) {
            accumulatedTicks -= need;
            level++;
            if (level >= 5) {
                accumulatedTicks = 0;
                break;
            }
            need = (long) DAYS_TO_NEXT[level - 1] * CommissionBoard.DAY_TICKS;
            // 新的一级同样要求书架撑得住
            if (LibraryScale.levelFor(shelfCount) < level + 1) {
                break;
            }
        }
    }
}
