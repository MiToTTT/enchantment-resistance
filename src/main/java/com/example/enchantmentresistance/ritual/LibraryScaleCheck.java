package com.example.enchantmentresistance.ritual;

/**
 * 图书馆规模与有效等级的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.LibraryScaleCheck
 * </pre>
 */
public final class LibraryScaleCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("阈值是 16/32/64/128/256", LibraryScaleCheck::thresholds);
        check("有效等级受书架上限约束", LibraryScaleCheck::effectiveCapped);
        check("存下来的等级不会被书架拔高", LibraryScaleCheck::effectiveNotRaised);
        check("调试覆盖可以顶起有效等级", LibraryScaleCheck::effectiveOverride);
        check("差多少书架 / 下一级阈值", LibraryScaleCheck::remaining);

        System.out.println();
        if (failures == 0) {
            System.out.println("全部通过");
        } else {
            System.out.println(failures + " 项失败");
            System.exit(1);
        }
    }

    private static void check(String name, Runnable body) {
        try {
            body.run();
            System.out.println("[ok] " + name);
        } catch (AssertionError error) {
            failures++;
            System.out.println("[FAIL] " + name + " — " + error.getMessage());
        }
    }

    private static void thresholds() {
        int[] expected = {16, 32, 64, 128, 256};
        require(LibraryScale.THRESHOLDS.length == expected.length, "阈值数量不对");
        for (int i = 0; i < expected.length; i++) {
            require(LibraryScale.THRESHOLDS[i] == expected[i], "第 " + (i + 1) + " 级阈值不对");
        }
        require(LibraryScale.levelFor(15) == 0, "15 个书架连 I 级都不够");
        require(LibraryScale.levelFor(16) == 1, "16 个书架是 I 级");
        require(LibraryScale.levelFor(256) == 5, "256 个书架是 V 级");
    }

    private static void effectiveCapped() {
        require(LibraryScale.effectiveLevel(5, 0, 0) == 0, "没有书架时有效等级应为 0");
        require(LibraryScale.effectiveLevel(5, 16, 0) == 1, "16 个书架只能撑到 I 级");
        require(LibraryScale.effectiveLevel(5, 256, 0) == 5, "256 个书架撑满 V 级");
        require(LibraryScale.effectiveLevel(3, 64, 0) == 3, "64 个书架撑得住 III 级");
    }

    private static void effectiveNotRaised() {
        require(LibraryScale.effectiveLevel(1, 256, 0) == 1, "书架再多也不能拔高存下来的等级");
        require(LibraryScale.effectiveLevel(0, 256, 0) == 0, "0 级还是 0 级");
    }

    private static void effectiveOverride() {
        require(LibraryScale.effectiveLevel(5, 0, 5) == 5, "调试覆盖能无视书架");
        require(LibraryScale.effectiveLevel(5, 0, 99) == 5, "覆盖值上限是 5");
        require(LibraryScale.effectiveLevel(2, 0, 5) == 2, "覆盖不能超过存下来的等级");
    }

    private static void remaining() {
        require(LibraryScale.remainingToNext(16) == 16, "I 级还差 16 个书架到 II");
        require(LibraryScale.remainingToNext(256) == 0, "满级不再缺书架");
        require(LibraryScale.nextThreshold(16) == 32, "I 级的下一档是 32");
        require(LibraryScale.nextThreshold(256) == 256, "满级阈值保持 256");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private LibraryScaleCheck() {
    }
}
