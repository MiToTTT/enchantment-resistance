package com.example.enchantmentresistance.ritual;

/**
 * 讲台的图书馆规模：书架数量决定知识等级的上限。
 *
 * <p>检索范围以讲台为中心 水平 ±23、垂直 −6..+16（47×23×47）；书架数是 2 的幂逐级翻倍：
 * I 16 / II 32 / III 64 / IV 128 / V 256。
 *
 * <p>「规模是上限，时间是进度」——书架够了不代表立刻升级，还要等
 * {@link VillageKnowledge} 的时间积累。
 */
public final class LibraryScale {

    /** 每一级所需的书架数，下标 = 等级 - 1。 */
    public static final int[] THRESHOLDS = {16, 32, 64, 128, 256};

    /** 检索范围：水平 17、垂直 11、水平 17（以讲台为中心）。 */
    public static final int RANGE_HORIZONTAL = 17;
    public static final int RANGE_VERTICAL = 11;

    private LibraryScale() {
    }

    /** 这个书架数能撑到的最高知识等级；0 表示连 I 级都不到。 */
    public static int levelFor(int shelfCount) {
        int level = 0;
        for (int i = 0; i < THRESHOLDS.length; i++) {
            if (shelfCount >= THRESHOLDS[i]) {
                level = i + 1;
            } else {
                break;
            }
        }
        return level;
    }

    /** 升到下一级还需要多少书架；已满级返回 0。 */
    public static int remainingToNext(int shelfCount) {
        int level = levelFor(shelfCount);
        if (level >= THRESHOLDS.length) {
            return 0;
        }
        return Math.max(0, THRESHOLDS[level] - shelfCount);
    }

    /** 下一级需要的总数；已满级返回当前阈值的最大值。 */
    public static int nextThreshold(int shelfCount) {
        int level = levelFor(shelfCount);
        return level >= THRESHOLDS.length ? THRESHOLDS[THRESHOLDS.length - 1] : THRESHOLDS[level];
    }

    /** 有效知识等级 = min(存下来的等级, 书架撑到的等级)；调试覆盖可临时撑起。 */
    public static int effectiveLevel(int storedLevel, int shelfCount, int scaleOverride) {
        int supported = Math.max(levelFor(shelfCount), Math.min(5, Math.max(0, scaleOverride)));
        return Math.min(Math.max(0, storedLevel), supported);
    }

    /** 这些书架撑得起某个知识等级吗。 */
    public static boolean supports(int shelfCount, int level) {
        if (level <= 0) {
            return true;
        }
        int index = Math.min(level, THRESHOLDS.length) - 1;
        return shelfCount >= THRESHOLDS[index];
    }
}
