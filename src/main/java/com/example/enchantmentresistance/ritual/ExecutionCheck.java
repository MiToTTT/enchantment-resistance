package com.example.enchantmentresistance.ritual;

import java.util.Map;
import java.util.Random;

/**
 * 交材料 → 计时 → 结算 → 记录重做 的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.ExecutionCheck
 * </pre>
 */
public final class ExecutionCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("材料不够时不能交，且什么都不扣", ExecutionCheck::cannotPay);
        check("交完扣光刚需与材料", ExecutionCheck::payDeducts);
        check("早于 2 天结算会抛异常", ExecutionCheck::timingTooEarly);
        check("成功给产物，失败走失败表", ExecutionCheck::resolveBoth);
        check("重做材料 ×1.5 向上取整", ExecutionCheck::scaleUp);
        check("重做四次后不可再重做", ExecutionCheck::maxRedos);
        check("每次重做 +5% 成功率", ExecutionCheck::redoBonus);
        check("记录按最近动过排序", ExecutionCheck::recordOrdering);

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

    private static RitualOrders.Order order(Random random) {
        RitualDefinition def = RitualFactory.roll(random, RitualType.TIER2_MAIN);
        RitualOrders.Order order = RitualOrders.roll(random, def);
        require(order != null, "测试用例应当能掷出委托");
        return order;
    }

    private static void cannotPay() {
        Random random = new Random(1);
        RitualOrders.Order order = order(random);
        ItemStore.Simple store = new ItemStore.Simple();
        require(!RitualExecution.canPay(store, order), "空背包不该能交");
        require(RitualExecution.start(store, order, 0) == null, "交不了应返回 null");
        require(store.snapshot().isEmpty(), "不该扣任何东西");
    }

    private static void payDeducts() {
        Random random = new Random(2);
        RitualOrders.Order order = order(random);
        ItemStore.Simple store = new ItemStore.Simple();
        for (Map.Entry<String, Integer> cost : RitualExecution.costOf(order).entrySet()) {
            store.add(cost.getKey(), cost.getValue());
        }
        require(RitualExecution.canPay(store, order), "刚好够应当能交");
        RitualExecution.Pending pending = RitualExecution.start(store, order, 0);
        require(pending != null, "开始应当成功");
        for (Map.Entry<String, Integer> cost : RitualExecution.costOf(order).entrySet()) {
            require(store.count(cost.getKey()) == 0, cost.getKey() + " 应当被扣光");
        }
    }

    private static void timingTooEarly() {
        Random random = new Random(3);
        RitualOrders.Order order = order(random);
        ItemStore.Simple store = new ItemStore.Simple();
        for (Map.Entry<String, Integer> cost : RitualExecution.costOf(order).entrySet()) {
            store.add(cost.getKey(), cost.getValue());
        }
        RitualExecution.Pending pending = RitualExecution.start(store, order, 0);
        require(pending != null, "应当能开始");
        try {
            RitualExecution.resolve(random, pending, 1, 1, 0,
                    WeatherAffinity.none(), WeatherType.CLEAR);
            throw new AssertionError("早于 2 天结算应当抛异常");
        } catch (IllegalStateException expected) {
            // 正常
        }
    }

    private static void resolveBoth() {
        Random random = new Random(4);
        RitualOrders.Order order = order(random);
        ItemStore.Simple store = new ItemStore.Simple();
        for (Map.Entry<String, Integer> cost : RitualExecution.costOf(order).entrySet()) {
            store.add(cost.getKey(), cost.getValue());
        }
        RitualExecution.Pending pending = RitualExecution.start(store, order, 0);
        require(pending != null, "应当能开始");
        require(!pending.isDone(CommissionBoard.REFRESH_INTERVAL - 1), "不到 2 天不该完成");
        require(pending.isDone(CommissionBoard.REFRESH_INTERVAL), "满 2 天应当完成");

        boolean sawSuccess = false;
        boolean sawFailure = false;
        for (int i = 0; i < 2000 && !(sawSuccess && sawFailure); i++) {
            RitualExecution.Outcome outcome = RitualExecution.resolve(
                    random, pending, CommissionBoard.REFRESH_INTERVAL,
                    1, 0, WeatherAffinity.none(), WeatherType.CLEAR);
            if (outcome.success()) {
                sawSuccess = true;
                require(!outcome.items().isEmpty(), "成功应给产物");
            } else {
                sawFailure = true;
            }
        }
        require(sawSuccess && sawFailure, "成败都该出现");
    }

    private static void scaleUp() {
        Random random = new Random(5);
        RitualOrders.Order order = order(random);
        RitualOrders.Order scaled = RitualRecord.scale(order, RitualRecord.REDO_MULTIPLIER);
        require(scaled.offering().materials().size() == order.offering().materials().size(),
                "材料种类不该变");
        for (int i = 0; i < scaled.offering().materials().size(); i++) {
            int before = order.offering().materials().get(i).count();
            int after = scaled.offering().materials().get(i).count();
            require(after == Math.max(1, (int) Math.ceil(before * 1.5f)),
                    "数量应按 1.5 倍向上取整：" + before + " -> " + after);
        }
    }

    private static void maxRedos() {
        RitualRecord record = new RitualRecord();
        RitualRecord.Entry entry = record.add(RitualType.TIER2_MAIN,
                RitualType.ProductOption.enchant("III–IV", 3, 4), 0);
        for (int i = 0; i < RitualRecord.MAX_REDOS; i++) {
            require(entry.canRedo(), "第 " + (i + 1) + " 次重做前应当可以");
            require(record.redo(entry, 100 * (i + 1)), "第 " + (i + 1) + " 次重做应当成功");
        }
        require(!entry.canRedo(), "四次之后不应再能重做");
        require(!record.redo(entry, 999), "再来一次应当被拒绝");
    }

    private static void redoBonus() {
        RitualRecord record = new RitualRecord();
        RitualRecord.Entry entry = record.add(RitualType.TIER3_COMMON,
                RitualType.ProductOption.enchant("V", 5, 5), 0);
        require(Math.abs(entry.successBonus()) < 0.01f, "没重做过没有加成");
        record.redo(entry, 10);
        require(Math.abs(entry.successBonus() - 5f) < 0.01f, "重做一次 +5");
        record.redo(entry, 20);
        require(Math.abs(entry.successBonus() - 10f) < 0.01f, "重做两次 +10");
    }

    private static void recordOrdering() {
        RitualRecord record = new RitualRecord();
        RitualRecord.Entry first = record.add(RitualType.TIER1_MAIN,
                RitualType.ProductOption.enchant("I–II", 1, 2), 0);
        RitualRecord.Entry second = record.add(RitualType.TIER2_MAIN,
                RitualType.ProductOption.enchant("III–IV", 3, 4), 10);
        require(record.entries().get(0) == second, "最近新增的排最前");
        record.redo(first, 20);
        require(record.entries().get(0) == first, "重做过的应当跳到最前");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private ExecutionCheck() {
    }
}
