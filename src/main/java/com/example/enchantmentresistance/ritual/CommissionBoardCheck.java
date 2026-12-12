package com.example.enchantmentresistance.ritual;

import java.util.Random;

/**
 * 委托板的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.CommissionBoardCheck
 * </pre>
 */
public final class CommissionBoardCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("槽位数 1/2/2/3/4", CommissionBoardCheck::slotCounts);
        check("非保底槽 0/1/1/2/3", CommissionBoardCheck::lowTierCounts);
        check("保底槽总是本级仪式", CommissionBoardCheck::guaranteedIsCurrentTier);
        check("非保底槽：50% 当前最高，其余平分", CommissionBoardCheck::nonGuaranteedDistribution);
        check("少于 2 条时半天补一条，2 条后恢复 1 天", CommissionBoardCheck::refreshOne);
        check("离开 10 天，补算但不超过槽位", CommissionBoardCheck::catchUp);
        check("板子满了进后台缓存，最多 2 条", CommissionBoardCheck::pendingCap);
        check("拒绝后有缓存就顶上来", CommissionBoardCheck::rejectPromotesPending);
        check("拒绝不存在的槽返回 false", CommissionBoardCheck::rejectEmpty);
        check("没登记图书馆：不备委托、不能委托", CommissionBoardCheck::notRegistered);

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

    private static void slotCounts() {
        require(CommissionBoard.slotCount(1) == 1, "I 级 1");
        require(CommissionBoard.slotCount(2) == 2, "II 级 2");
        require(CommissionBoard.slotCount(3) == 2, "III 级 2");
        require(CommissionBoard.slotCount(4) == 3, "IV 级 3");
        require(CommissionBoard.slotCount(5) == 4, "V 级 4");
    }

    private static void lowTierCounts() {
        require(CommissionBoard.lowTierSlotCount(1) == 0, "I 级没有低阶槽");
        require(CommissionBoard.lowTierSlotCount(2) == 1, "II 级 1 个非保底槽");
        require(CommissionBoard.lowTierSlotCount(3) == 1, "III 级 1");
        require(CommissionBoard.lowTierSlotCount(4) == 2, "IV 级 2");
        require(CommissionBoard.lowTierSlotCount(5) == 3, "V 级 3");
    }

    private static void guaranteedIsCurrentTier() {
        Random random = new Random(1);
        for (int level = 1; level <= 5; level++) {
            CommissionBoard board = CommissionBoard.create(level, 0);
            board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 10, random);
            RitualDefinition first = board.slots().get(0);
            require(first != null, level + " 级保底槽该有东西");
            require(first.tier() == CommissionBoard.maxRitualTier(level),
                    level + " 级保底应为 " + CommissionBoard.maxRitualTier(level)
                            + " 级仪式，实际 " + first.tier());
        }
    }

    private static void nonGuaranteedDistribution() {
        Random random = new Random(2);
        int top = 0;
        int lower = 0;
        for (int round = 0; round < 200; round++) {
            CommissionBoard board = CommissionBoard.create(5, 0);
            board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 10, random);
            for (int i = 1; i < board.slots().size(); i++) {
                RitualDefinition def = board.slots().get(i);
                if (def == null) {
                    continue;
                }
                if (def.tier() == 3) {
                    top++;
                } else {
                    lower++;
                }
            }
        }
        require(top > 0 && lower > 0, "最高级与低等级都该出现");
        double ratio = top / (double) (top + lower);
        require(ratio > 0.4 && ratio < 0.6,
                "非保底槽最高级占比应约 50%，实际 " + ratio);
    }
    private static void refreshOne() {
        Random random = new Random(3);
        CommissionBoard board = CommissionBoard.create(3, 0);
        require(board.slots().get(0) == null, "一开始板子是空的");
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL / 2 - 1, random);
        require(board.slots().get(0) == null, "空板时不到半天不该补");
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL / 2, random);
        require(board.slots().get(0) != null, "空板时半天应补一条");
        // 板上 1 条（仍少于 2），再过半天补第二条
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL, random);
        require(board.slots().get(1) != null, "1 条时再半天应补第二条");
        // 板上 2 条后恢复 1 天一条
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 2 - 1, random);
        require(board.slots().size() == 2 && board.pendingCount() == 0, "2 条后不到 1 天不该补");
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 2, random);
        require(board.pendingCount() == 1, "2 条后满 1 天应补一条（进缓存）");
    }

    private static void catchUp() {
        Random random = new Random(4);
        CommissionBoard board = CommissionBoard.create(5, 0);
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 10, random);
        int filled = 0;
        for (RitualDefinition def : board.slots()) {
            if (def != null) {
                filled++;
            }
        }
        require(filled == 4, "V 级应补满 4 条，实际 " + filled);
        // 10 个间隔 > 4 个槽，多出来的应当进后台缓存（上限 2 条）
        require(board.pendingCount() == 2, "补满之后应当攒 2 条缓存");
    }

    private static void pendingCap() {
        Random random = new Random(5);
        CommissionBoard board = CommissionBoard.create(1, 0);
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 20, random);
        require(board.slots().get(0) != null, "槽位应有 1 条");
        require(board.pendingCount() == 2, "后台应有 2 条缓存");
        // 再推很多个间隔，缓存也不该涨
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 40, random);
        require(board.pendingCount() == 2, "缓存仍在 2 条");
    }

    private static void rejectPromotesPending() {
        Random random = new Random(6);
        CommissionBoard board = CommissionBoard.create(1, 0);
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 20, random);
        RitualDefinition before = board.pending();
        require(before != null, "先要有缓存");
        require(board.reject(0), "拒绝应当成功");
        require(board.slots().get(0) == before, "缓存那条应当顶上来");
        require(board.pendingCount() == 1, "缓存应剩 1 条");
    }

    private static void rejectEmpty() {
        CommissionBoard board = CommissionBoard.create(1, 0);
        require(!board.reject(0), "空槽拒绝应返回 false");
        require(!board.reject(9), "越界拒绝应返回 false");
    }

    private static void notRegistered() {
        Random random = new Random(7);
        CommissionBoard board = CommissionBoard.create(3, 0);
        board.setRegistered(false);
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 10, random);
        require(board.slots().get(0) == null, "没登记时不该备委托");
        require(board.pendingCount() == 0, "没登记时不该攒缓存");
        require(!board.canAcceptWork(), "没登记时不能接委托");

        board.setRegistered(true);
        board.advanceTo(CommissionBoard.REFRESH_INTERVAL * 11, random);
        require(board.slots().get(0) != null, "登记后应当开始出委托");
        require(board.canAcceptWork(), "登记后应当能接委托");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private CommissionBoardCheck() {
    }
}
