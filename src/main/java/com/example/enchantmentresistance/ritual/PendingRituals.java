package com.example.enchantmentresistance.ritual;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Arrays;

/**
 * 一座讲台上三格「进行中的委托」的状态。
 *
 * <p>只负责存数据；结算/提醒的流程仍在讲台方块实体里。存档键沿用
 * {@code the_demo_pend* }，旧存档可直接读。
 */
public final class PendingRituals {

    public final long[] finish = new long[3];
    public final String[] product = new String[3];
    public final String[] result = new String[3];
    public final String[] cost = new String[3];
    public final int[] redo = new int[3];
    public final boolean[] record = new boolean[3];
    public final int[] tier = new int[3];
    public final String[] owner = new String[3];

    public PendingRituals() {
        Arrays.fill(this.product, "");
        Arrays.fill(this.result, "");
        Arrays.fill(this.cost, "");
        Arrays.fill(this.owner, "");
    }

    public void save(ValueOutput output) {
        for (int i = 0; i < 3; i++) {
            output.putLong("the_demo_pend" + i + "_finish", this.finish[i]);
            output.putString("the_demo_pend" + i + "_product", this.product[i]);
            output.putString("the_demo_pend" + i + "_result", this.result[i]);
            output.putInt("the_demo_pend" + i + "_tier", this.tier[i]);
            output.putString("the_demo_pend" + i + "_cost", this.cost[i]);
            output.putInt("the_demo_pend" + i + "_redo", this.redo[i]);
            output.putBoolean("the_demo_pend" + i + "_record", this.record[i]);
            output.putString("the_demo_pend" + i + "_owner", this.owner[i]);
        }
    }

    public void load(ValueInput input) {
        for (int i = 0; i < 3; i++) {
            this.finish[i] = input.getLongOr("the_demo_pend" + i + "_finish", 0);
            this.product[i] = input.getStringOr("the_demo_pend" + i + "_product", "");
            this.result[i] = input.getStringOr("the_demo_pend" + i + "_result", "");
            this.tier[i] = input.getIntOr("the_demo_pend" + i + "_tier", 0);
            this.cost[i] = input.getStringOr("the_demo_pend" + i + "_cost", "");
            this.redo[i] = input.getIntOr("the_demo_pend" + i + "_redo", 0);
            this.record[i] = input.getBooleanOr("the_demo_pend" + i + "_record", false);
            this.owner[i] = input.getStringOr("the_demo_pend" + i + "_owner", "");
        }
    }

    /** 清空一格（结算完 / 重新接单）。 */
    public void clear(int slot) {
        this.finish[slot] = 0;
        this.product[slot] = "";
        this.result[slot] = "";
        this.cost[slot] = "";
        this.redo[slot] = 0;
        this.record[slot] = false;
        this.tier[slot] = 0;
        this.owner[slot] = "";
    }

    /** 这一格的计时到了没有。 */
    public boolean ready(int slot, long now) {
        return this.finish[slot] > 0 && now >= this.finish[slot];
    }
}
