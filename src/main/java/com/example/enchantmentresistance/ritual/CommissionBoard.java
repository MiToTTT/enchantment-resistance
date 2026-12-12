package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 委托板。
 *
 * <p>规则来自企划与工作台：
 * <ul>
 *   <li>槽位 I→V：1 / 2 / 2 / 3 / 4</li>
 *   <li>每级固定 1 条**保底**：本级（当前最高等级）的仪式</li>
 *   <li>其余槽：50% 出当前最高等级，剩下的 50% 由更低等级平分</li>
 *   <li>非保底槽数量：I–V = 0 / 1 / 1 / 2 / 3</li>

 *   <li>每 1 天补一条；玩家离开期间按时间补算</li>
 *   <li>板上满了就进后台缓存，最多 2 条</li>
 *   <li>委托不过期，只能被拒绝；拒绝后腾出位置，后台那条顶上来</li>
 * </ul>
 */
public final class CommissionBoard {

    /** 游戏内一天的刻数。 */
    public static final long DAY_TICKS = 24000L;

    /** 刷新间隔：1 天。 */
    public static final long REFRESH_INTERVAL = DAY_TICKS;

    /** 后台最多缓存几条。 */
    public static final int MAX_PENDING = 2;

    private final int villageLevel;
    private final List<RitualDefinition> slots;
    private final List<RitualDefinition> pending = new ArrayList<>();
    private long lastRefreshTick;
    private boolean libraryOk = true;
    private boolean registered = true;

    private CommissionBoard(int villageLevel, long startTick) {
        this.villageLevel = Math.max(1, Math.min(5, villageLevel));
        this.slots = new ArrayList<>();
        for (int i = 0; i < slotCount(villageLevel); i++) {
            slots.add(null);
        }
        this.lastRefreshTick = startTick;
    }

    public static CommissionBoard create(int villageLevel, long now) {
        return new CommissionBoard(villageLevel, now);
    }

    /** 槽位总数：1 / 2 / 2 / 3 / 4。 */
    public static int slotCount(int villageLevel) {
        int level = Math.max(1, Math.min(5, villageLevel));
        return switch (level) {
            case 1 -> 1;
            case 2, 3 -> 2;
            case 4 -> 3;
            default -> 4;
        };
    }

    /** 非保底槽数量：I–V = 0 / 1 / 1 / 2 / 3。 */
    public static int lowTierSlotCount(int villageLevel) {
        int level = Math.max(1, Math.min(5, villageLevel));
        return switch (level) {
            case 1 -> 0;
            case 2, 3 -> 1;
            case 4 -> 2;
            default -> 3;
        };
    }

    /**
     * 这个村庄等级能做的最高仪式等级。
     *
     * <p>解锁：村庄 I → 仪式 I，村庄 III → 仪式 II，村庄 V → 仪式 III。
     */
    public static int maxRitualTier(int villageLevel) {
        int level = Math.max(1, Math.min(5, villageLevel));
        if (level >= 5) {
            return 3;
        }
        return level >= 3 ? 2 : 1;
    }

    /** 第几个槽是保底槽（最前那个）。 */
    public static int guaranteedSlotIndex() {
        return 0;
    }

    public int villageLevel() {
        return villageLevel;
    }

    /** 槽位快照；空槽是 null。 */
    public List<RitualDefinition> slots() {
        return new ArrayList<>(slots);
    }

    public RitualDefinition pending() {
        return this.pending.isEmpty() ? null : this.pending.get(0);
    }

    public int pendingCount() {
        return this.pending.size();
    }

    public long lastRefreshTick() {
        return lastRefreshTick;
    }

    /** 把时间推进到 now，按间隔补算；板上委托少于 2 条时积累速度翻倍。 */
    public void advanceTo(long now, Random random) {
        if (now <= lastRefreshTick) {
            return;
        }
        if (!registered || !libraryOk) {
            // 没登记图书馆、或书架撑不住当前等级：不生成新委托，时间也不攒
            lastRefreshTick = now;
            return;
        }
        while (true) {
            long interval = occupiedSlots() < 2 ? REFRESH_INTERVAL / 2 : REFRESH_INTERVAL;
            if (now - lastRefreshTick < interval) {
                break;
            }
            lastRefreshTick += interval;
            addOne(random);
        }
    }

    /** 板上已经有几条委托（不含后台缓存）。 */
    private int occupiedSlots() {
        int count = 0;
        for (RitualDefinition slot : slots) {
            if (slot != null) {
                count++;
            }
        }
        return count;
    }

    /**
     * 这座讲台有没有建立图书馆。
     *
     * <p>没建立时整套东西都不许动：不准备委托、不能进行委托、不积累。
     * 界面上那一页只剩「建立图书馆」。
     */
    public void setRegistered(boolean value) {
        this.registered = value;
    }

    public boolean isRegistered() {
        return registered;
    }

    /**
     * 书架是否撑得起当前知识等级。
     *
     * <p>撑不住时：停止积累、不准备新委托、也不能进行委托。已存在的委托保留。
     */
    public void setLibraryOk(boolean ok) {
        this.libraryOk = ok;
    }

    public boolean isLibraryOk() {
        return libraryOk;
    }

    /** 现在能不能接委托——没登记图书馆、或书架不够就不行。 */
    public boolean canAcceptWork() {
        return registered && libraryOk;
    }

    /** 往板子上补一条；满了就进后台缓存。 */
    private void addOne(Random random) {
        int empty = firstEmptySlot();
        if (empty >= 0) {
            slots.set(empty, rollRitual(random, empty));
            return;
        }
        if (this.pending.size() < MAX_PENDING) {
            this.pending.add(rollRitual(random, slots.size() - 1));
        }
    }

    private int firstEmptySlot() {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i) == null) {
                return i;
            }
        }
        return -1;
    }

    /** 第 index 个槽该出什么等级的仪式。 */
    private RitualDefinition rollRitual(Random random, int index) {
        int topTier = maxRitualTier(villageLevel);
        if (index == guaranteedSlotIndex()) {
            return rollOfTier(random, topTier);
        }
        if (topTier <= 1) {
            return rollOfTier(random, 1);
        }
        // 非保底槽：50% 当前最高，另外 50% 由更低等级平分
        int tier = random.nextFloat() < 0.5F ? topTier : 1 + random.nextInt(topTier - 1);
        return rollOfTier(random, tier);
    }

    /** 按档位占比抽一场该等级的仪式。 */
    public static RitualDefinition rollOfTier(Random random, int tier) {
        List<RitualType> pool = new ArrayList<>();
        int total = 0;
        for (RitualType type : RitualType.values()) {
            if (type.tier() == tier) {
                pool.add(type);
                total += type.sharePercent();
            }
        }
        if (pool.isEmpty()) {
            throw new IllegalStateException("没有等级 " + tier + " 的仪式");
        }
        int roll = random.nextInt(total);
        for (RitualType type : pool) {
            roll -= type.sharePercent();
            if (roll < 0) {
                return RitualFactory.roll(random, type);
            }
        }
        return RitualFactory.roll(random, pool.get(pool.size() - 1));
    }

    /**
     * 拒绝一条委托：腾出位置，后台缓存的那条立刻顶上来。
     *
     * <p>委托不过期，所以这是唯一的移除方式。
     */
    public boolean reject(int index) {
        if (index < 0 || index >= slots.size() || slots.get(index) == null) {
            return false;
        }
        slots.set(index, this.pending.isEmpty() ? null : this.pending.remove(0));
        return true;
    }
}
