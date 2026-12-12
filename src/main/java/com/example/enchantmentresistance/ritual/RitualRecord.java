package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 仪式记录与本村的重做。
 *
 * <ul>
 *   <li>执行过的仪式记入记录，可以点名重做</li>
 *   <li>重做材料每次 ×1.5，四次之后「过于昂贵」，不能再做</li>
 *   <li>每次重做成功率 +5%（村民更熟练），按单条仪式计</li>
 *   <li>记录排序：最近新增 / 最近重做的排在最前</li>
 * </ul>
 */
public final class RitualRecord {

    /** 每次重做的材料倍率。 */
    public static final float REDO_MULTIPLIER = 1.5f;

    /** 最多重做几次。 */
    public static final int MAX_REDOS = 4;

    private final List<Entry> entries = new ArrayList<>();

    /** 一条记录：哪场仪式、重做过几次、最后一次动的时间。 */
    public static final class Entry {
        private final RitualType type;
        private final RitualType.ProductOption product;
        private int redoCount;
        private long lastTouched;

        Entry(RitualType type, RitualType.ProductOption product, long now) {
            this.type = type;
            this.product = product;
            this.lastTouched = now;
        }

        public RitualType type() {
            return type;
        }

        public RitualType.ProductOption product() {
            return product;
        }

        public int redoCount() {
            return redoCount;
        }

        public long lastTouched() {
            return lastTouched;
        }

        /** 这一条还能不能重做。 */
        public boolean canRedo() {
            return redoCount < MAX_REDOS;
        }

        /** 下一次重做的材料倍率。 */
        public float nextMultiplier() {
            return (float) Math.pow(REDO_MULTIPLIER, redoCount + 1);
        }

        /** 这一条目前的熟练度加成（百分点）。 */
        public float successBonus() {
            return SuccessChance.redoBonus(redoCount);
        }
    }

    /** 记下一条新执行的仪式。 */
    public Entry add(RitualType type, RitualType.ProductOption product, long now) {
        Entry entry = new Entry(type, product, now);
        entries.add(entry);
        sort();
        return entry;
    }

    /** 按最近动过的时间排序，最近的在前。 */
    private void sort() {
        entries.sort((a, b) -> Long.compare(b.lastTouched, a.lastTouched));
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    /** 重做一次：消耗一次机会并刷新时间。 */
    public boolean redo(Entry entry, long now) {
        if (entry == null || !entries.contains(entry) || !entry.canRedo()) {
            return false;
        }
        entry.redoCount += 1;
        entry.lastTouched = now;
        sort();
        return true;
    }

    /**
     * 按倍率放大一条委托的材料。
     *
     * <p>数量向上取整，避免 ×1.5 之后出现半件材料。
     */
    public static RitualOrders.Order scale(RitualOrders.Order order, float multiplier) {
        List<OfferingBuilder.Picked> scaled = new ArrayList<>();
        for (OfferingBuilder.Picked picked : order.offering().materials()) {
            int count = Math.max(1, (int) Math.ceil(picked.count() * multiplier));
            scaled.add(new OfferingBuilder.Picked(picked.entry(), count));
        }
        int total = 0;
        for (OfferingBuilder.Picked picked : scaled) {
            total += picked.weightTotal();
        }
        OfferingBuilder.Offering offering = new OfferingBuilder.Offering(
                scaled, total, order.offering().target(), order.offering().genericShare());
        return new RitualOrders.Order(order.ritual(), order.essentials(), offering);
    }

    /** 方便显示：一条记录现在的成功率。 */
    public float successChance(Entry entry, int villageLevel,
                               WeatherAffinity weather, WeatherType current) {
        return SuccessChance.total(villageLevel, entry.redoCount(), weather, current);
    }

    /** 便于调试输出。 */
    public Map<String, Integer> summary() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (Entry entry : entries) {
            map.merge(entry.product().label() + "×" + (entry.redoCount() + 1), 1, Integer::sum);
        }
        return map;
    }
}
