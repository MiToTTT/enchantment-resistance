package com.example.enchantmentresistance.ritual;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * 一座讲台的图书馆状态：登记、知识等级、积累时间、书架数、调试覆盖。
 *
 * <p>只负责存数据；推进/登记的逻辑仍在讲台方块实体里。存档键沿用
 * {@code the_demo_*}，旧存档可直接读。
 */
public final class LibraryState {

    public boolean registered;
    public int level = 1;
    public long accumulated;
    public long lastTick;
    public boolean failed;

    /** 最近一次扫描到的书架数（运行时，不存档）。 */
    public int shelves;

    /** 调试覆盖的知识等级（运行时，不存档）。 */
    public int scaleOverride;

    public void save(ValueOutput output) {
        output.putBoolean("the_demo_registered", this.registered);
        output.putInt("the_demo_level", this.level);
        output.putLong("the_demo_accumulated", this.accumulated);
        output.putLong("the_demo_last_tick", this.lastTick);
        output.putBoolean("the_demo_failed", this.failed);
    }

    public void load(ValueInput input) {
        this.registered = input.getBooleanOr("the_demo_registered", false);
        this.level = input.getIntOr("the_demo_level", 1);
        this.accumulated = input.getLongOr("the_demo_accumulated", 0);
        this.lastTick = input.getLongOr("the_demo_last_tick", 0);
        this.failed = input.getBooleanOr("the_demo_failed", false);
    }
}
