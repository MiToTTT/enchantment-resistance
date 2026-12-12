package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 一条委托从交材料到出结果的完整流程。
 *
 * <ul>
 *   <li>交材料：刚需 + 材料清单都要在物品栏里，一次性扣掉，扣完开始计时</li>
 *   <li>计时：2 天（{@link CommissionBoard#REFRESH_INTERVAL}）</li>
 *   <li>结算：算成功率（基础 + 熟练度 + 天气），成功给产物，失败走 {@link RitualFailure}</li>
 *   <li>材料不返还——失败也不退</li>
 * </ul>
 */
public final class RitualExecution {

    private RitualExecution() {
    }

    /** 正在进行的委托。 */
    public record Pending(RitualOrders.Order order, long startTick, long finishTick) {
        public boolean isDone(long now) {
            return now >= finishTick;
        }
    }

    /** 结算结果。 */
    public record Outcome(boolean success, List<RitualFailure.Item> items, float chance) {
    }

    /** 把刚需和材料合成一张「要交哪些东西」的清单（同 id 会合并）。 */
    public static Map<String, Integer> costOf(RitualOrders.Order order) {
        Map<String, Integer> cost = new LinkedHashMap<>();
        for (RitualDefinition.Required required : order.essentials()) {
            cost.merge(required.itemId(), required.count(), Integer::sum);
        }
        for (OfferingBuilder.Picked picked : order.offering().materials()) {
            cost.merge(picked.entry().itemId(), picked.count(), Integer::sum);
        }
        return cost;
    }

    /** 检查能不能交。 */
    public static boolean canPay(ItemStore store, RitualOrders.Order order) {
        for (Map.Entry<String, Integer> entry : costOf(order).entrySet()) {
            if (store.count(entry.getKey()) < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 交材料并开始计时。
     *
     * @return 材料不够、或图书馆规模不达标时返回 null，且不扣任何东西
     */
    public static Pending start(ItemStore store, RitualOrders.Order order, long now,
                                CommissionBoard board) {
        if (board != null && !board.canAcceptWork()) {
            return null;
        }
        if (!canPay(store, order)) {
            return null;
        }
        for (Map.Entry<String, Integer> entry : costOf(order).entrySet()) {
            store.remove(entry.getKey(), entry.getValue());
        }
        return new Pending(order, now, now + CommissionBoard.REFRESH_INTERVAL);
    }

    /** 不带委托板的版本：只检查材料。 */
    public static Pending start(ItemStore store, RitualOrders.Order order, long now) {
        return start(store, order, now, null);
    }

    /**
     * 结算。
     *
     * @param currentWeather 当前天气，用于天气加成；没有天气的维度传 null 或 none()
     */
    public static Outcome resolve(Random random, Pending pending, long now,
                                  int villageLevel, int redoCount,
                                  WeatherAffinity weather, WeatherType currentWeather) {
        if (!pending.isDone(now)) {
            throw new IllegalStateException("还没到时间");
        }
        float chance = SuccessChance.total(villageLevel, redoCount, weather, currentWeather);
        boolean success = SuccessChance.roll(random, chance);

        RitualType.ProductOption product = pending.order().ritual().product();
        if (success) {
            List<RitualFailure.Item> items = new ArrayList<>();
            items.add(new RitualFailure.Item(product.kind().id(), 1));
            return new Outcome(true, items, chance);
        }
        return new Outcome(false, RitualFailure.roll(random, product).items(), chance);
    }
}
