package com.example.enchantmentresistance.ritual;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 一座讲台的委托板状态：四行委托、五条记录、后台缓存、刷新计时。
 *
 * <p>存档键沿用 {@code the_demo_*}，旧存档可直接读；刷新/生成逻辑仍在讲台方块实体里。
 */
public final class CommissionBoardState {

    public final String[] rowResult = new String[4];
    public final String[] rowNeed = new String[4];
    public final String[] rowCost = new String[4];
    public final String[] rowProduct = new String[4];
    public final String[] rowWeather = new String[4];
    public final int[] rowTier = new int[4];
    public final int[] rowCount = {1, 1, 1, 1};
    public final String[] recordLines = new String[5];
    public final String[] recordProduct = new String[5];
    public final String[] recordCost = new String[5];
    public final int[] recordRedo = new int[5];
    /** 板子满时攒下的委托，最多 2 条。 */
    public final List<CommissionData> pending = new ArrayList<>();
    public long boardRefresh;

    public CommissionBoardState() {
        Arrays.fill(this.rowResult, "");
        Arrays.fill(this.rowNeed, "");
        Arrays.fill(this.rowCost, "");
        Arrays.fill(this.rowProduct, "");
        Arrays.fill(this.rowWeather, "");
        Arrays.fill(this.recordLines, "");
        Arrays.fill(this.recordProduct, "");
        Arrays.fill(this.recordCost, "");
    }

    public void save(ValueOutput output) {
        output.putLong("the_demo_board_refresh", this.boardRefresh);

        // 新的缓存列表
        output.putInt("the_demo_cache_count", this.pending.size());
        for (int i = 0; i < this.pending.size(); i++) {
            CommissionData data = this.pending.get(i);
            output.putString("the_demo_cache" + i + "_result", data.result());
            output.putString("the_demo_cache" + i + "_need", data.need());
            output.putString("the_demo_cache" + i + "_cost", data.cost());
            output.putString("the_demo_cache" + i + "_product", data.product());
            output.putString("the_demo_cache" + i + "_weather", data.weather());
            output.putInt("the_demo_cache" + i + "_tier", data.tier());
            output.putInt("the_demo_cache" + i + "_count", data.count());
        }

        // 旧版单条缓存：写第一条，方便旧版本读档
        CommissionData first = this.pending.isEmpty() ? null : this.pending.get(0);
        output.putBoolean("the_demo_has_pending", first != null);
        if (first != null) {
            output.putString("the_demo_pend_result", first.result());
            output.putString("the_demo_pend_need", first.need());
            output.putString("the_demo_pend_cost", first.cost());
            output.putString("the_demo_pend_product", first.product());
            output.putString("the_demo_pend_weather", first.weather());
            output.putInt("the_demo_pend_tier", first.tier());
            output.putInt("the_demo_pend_count", first.count());
        }

        for (int i = 0; i < 5; i++) {
            output.putString("the_demo_record" + i, this.recordLines[i]);
            output.putString("the_demo_record" + i + "_product", this.recordProduct[i]);
            output.putString("the_demo_record" + i + "_cost", this.recordCost[i]);
            output.putInt("the_demo_record" + i + "_redo", this.recordRedo[i]);
        }
        for (int i = 0; i < 4; i++) {
            output.putString("the_demo_row" + i + "_result", this.rowResult[i]);
            output.putString("the_demo_row" + i + "_need", this.rowNeed[i]);
            output.putString("the_demo_row" + i + "_cost", this.rowCost[i]);
            output.putString("the_demo_row" + i + "_product", this.rowProduct[i]);
            output.putString("the_demo_row" + i + "_weather", this.rowWeather[i]);
            output.putInt("the_demo_row" + i + "_tier", this.rowTier[i]);
            output.putInt("the_demo_row" + i + "_count", this.rowCount[i]);
        }
    }

    public void load(ValueInput input) {
        this.boardRefresh = input.getLongOr("the_demo_board_refresh", 0);

        int cacheCount = input.getIntOr("the_demo_cache_count", -1);
        if (cacheCount >= 0) {
            for (int i = 0; i < cacheCount; i++) {
                String result = input.getStringOr("the_demo_cache" + i + "_result", "");
                if (result.isEmpty()) {
                    continue;
                }
                this.pending.add(new CommissionData(
                        result,
                        input.getStringOr("the_demo_cache" + i + "_need", ""),
                        input.getStringOr("the_demo_cache" + i + "_cost", ""),
                        input.getStringOr("the_demo_cache" + i + "_product", ""),
                        input.getStringOr("the_demo_cache" + i + "_weather", ""),
                        input.getIntOr("the_demo_cache" + i + "_tier", 0),
                        input.getIntOr("the_demo_cache" + i + "_count", 1)));
            }
        } else if (input.getBooleanOr("the_demo_has_pending", false)) {
            // 旧存档的单条缓存
            this.pending.add(new CommissionData(
                    input.getStringOr("the_demo_pend_result", ""),
                    input.getStringOr("the_demo_pend_need", ""),
                    input.getStringOr("the_demo_pend_cost", ""),
                    input.getStringOr("the_demo_pend_product", ""),
                    input.getStringOr("the_demo_pend_weather", ""),
                    input.getIntOr("the_demo_pend_tier", 0),
                    input.getIntOr("the_demo_pend_count", 1)));
        }

        for (int i = 0; i < 5; i++) {
            this.recordLines[i] = input.getStringOr("the_demo_record" + i, "");
            this.recordProduct[i] = input.getStringOr("the_demo_record" + i + "_product", "");
            this.recordCost[i] = input.getStringOr("the_demo_record" + i + "_cost", "");
            this.recordRedo[i] = input.getIntOr("the_demo_record" + i + "_redo", 0);
        }
        for (int i = 0; i < 4; i++) {
            this.rowResult[i] = input.getStringOr("the_demo_row" + i + "_result", "");
            this.rowNeed[i] = input.getStringOr("the_demo_row" + i + "_need", "");
            this.rowCost[i] = input.getStringOr("the_demo_row" + i + "_cost", "");
            this.rowProduct[i] = input.getStringOr("the_demo_row" + i + "_product", "");
            this.rowWeather[i] = input.getStringOr("the_demo_row" + i + "_weather", "");
            this.rowTier[i] = input.getIntOr("the_demo_row" + i + "_tier", 0);
            this.rowCount[i] = input.getIntOr("the_demo_row" + i + "_count", 1);
        }
    }
}
