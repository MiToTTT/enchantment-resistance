package com.example.enchantmentresistance.ritual;

/**
 * 图书馆规模与知识等级的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.LibraryCheck
 * </pre>
 */
public final class LibraryCheck {

    private static int failures = 0;

    private static final long DAY = CommissionBoard.DAY_TICKS;

    public static void main(String[] args) {
        check("书架阈值 16/32/64/128/256", LibraryCheck::thresholds);
        check("书架数换算等级", LibraryCheck::levelFor);
        check("距下一级还差多少", LibraryCheck::remaining);
        check("规模不够时冻结积累", LibraryCheck::freezeWithoutShelves);
        check("I→II 需要积累 1 天", LibraryCheck::oneDayToSecond);
        check("II→III 需要 2 天", LibraryCheck::twoDaysToThird);
        check("书架拆掉不掉级", LibraryCheck::noDowngrade);
        check("满级 V 后不再积累", LibraryCheck::maxLevel);
        check("书架不够当前等级：停止积累、不备委托、不能委托", LibraryCheck::libraryFailureGate);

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
        require(LibraryScale.THRESHOLDS.length == 5, "应当有 5 级");
        require(LibraryScale.THRESHOLDS[0] == 16, "I 级 16");
        require(LibraryScale.THRESHOLDS[4] == 256, "V 级 256");
        for (int i = 1; i < 5; i++) {
            require(LibraryScale.THRESHOLDS[i] == LibraryScale.THRESHOLDS[i - 1] * 2,
                    "应当逐级翻倍");
        }
    }

    private static void levelFor() {
        require(LibraryScale.levelFor(0) == 0, "0 个书架没有等级");
        require(LibraryScale.levelFor(15) == 0, "15 个还不够 I");
        require(LibraryScale.levelFor(16) == 1, "16 个到 I");
        require(LibraryScale.levelFor(63) == 2, "63 个还是 II");
        require(LibraryScale.levelFor(64) == 3, "64 个到 III");
        require(LibraryScale.levelFor(255) == 4, "255 个还是 IV");
        require(LibraryScale.levelFor(256) == 5, "256 个到 V");
        require(LibraryScale.levelFor(9999) == 5, "封顶 V");
    }

    private static void remaining() {
        require(LibraryScale.remainingToNext(16) == 16, "I 级 16 个，还差 16 到 II");
        require(LibraryScale.remainingToNext(0) == 16, "还没到 I，差 16");
        require(LibraryScale.remainingToNext(256) == 0, "满级不差");
    }

    private static void freezeWithoutShelves() {
        VillageKnowledge knowledge = VillageKnowledge.fresh(0);
        // 只有 20 个书架：够 I，但不够 II（32）
        knowledge.advanceTo(DAY * 3, 20);
        require(knowledge.level() == 1, "不该升级，实际 " + knowledge.level());
        require(knowledge.accumulatedTicks() == 0, "不该积累");
    }

    private static void oneDayToSecond() {
        VillageKnowledge knowledge = VillageKnowledge.fresh(0);
        knowledge.advanceTo(DAY - 1, 32);
        require(knowledge.level() == 1, "不到一天不该升级");
        knowledge.advanceTo(DAY, 32);
        require(knowledge.level() == 2, "满一天应到 II，实际 " + knowledge.level());
    }

    private static void twoDaysToThird() {
        VillageKnowledge knowledge = new VillageKnowledge(2, 0);
        knowledge.advanceTo(DAY * 2 - 1, 64);
        require(knowledge.level() == 2, "不到两天不该升级");
        knowledge.advanceTo(DAY * 2, 64);
        require(knowledge.level() == 3, "满两天应到 III，实际 " + knowledge.level());
    }

    private static void noDowngrade() {
        VillageKnowledge knowledge = new VillageKnowledge(3, 0);
        // 书架全拆了
        knowledge.advanceTo(DAY * 5, 0);
        require(knowledge.level() == 3, "拆掉书架不该掉级");
        // 补回来继续积累
        knowledge.advanceTo(DAY * 8, 128);
        require(knowledge.level() >= 3, "不该比原来低");
    }

    private static void maxLevel() {
        VillageKnowledge knowledge = new VillageKnowledge(5, 0);
        knowledge.advanceTo(DAY * 100, 9999);
        require(knowledge.level() == 5, "封顶 V");
        require(knowledge.accumulatedTicks() == 0, "满级不再积累");
    }

    private static void libraryFailureGate() {
        java.util.Random random = new java.util.Random(1);

        // 等级 III、书架只剩 20：撑不住
        VillageKnowledge knowledge = new VillageKnowledge(3, 0);
        knowledge.advanceTo(DAY * 3, 20);
        require(knowledge.accumulatedTicks() == 0, "书架不够时不该积累");

        CommissionBoard board = CommissionBoard.create(3, 0);
        board.setLibraryOk(LibraryScale.supports(20, 3));
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 5, random);
        require(board.slots().get(0) == null, "书架不够时不该备委托");
        require(!board.canAcceptWork(), "书架不够时不能接委托");

        // 补到 64 个：恢复
        board.setLibraryOk(LibraryScale.supports(64, 3));
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 6, random);
        require(board.slots().get(0) != null, "书架补够后应当恢复生成");
        require(board.canAcceptWork(), "书架补够后应当能接委托");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private LibraryCheck() {
    }
}
