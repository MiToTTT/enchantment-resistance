package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.EnchantmentResistance;
import com.mojang.serialization.Codec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 附魔方案的世界级存盘。
 *
 * <p>键是（玩家 UUID，物品注册名 + 书组签名）：同一组书、同一件物品类型对每位玩家
 * 各存一份，换附魔台、换一件同类型装备、退出重进世界都读同一份；换书则是另一份。
 * 完成附魔后由 {@link PlanService} 删除该记录，下次放进来重新随机。
 *
 * <p>必须挂在<b>主世界</b>的数据存储上（{@link #get} 里固定走 overworld），
 * 否则下界/末地的附魔台会各存一套，跨维度就不共享了。
 */
public final class EnchantPlans extends SavedData {

    public static final Codec<EnchantPlans> CODEC = Codec.unboundedMap(
                    Codec.STRING,
                    Codec.unboundedMap(Codec.STRING, EnchantPlan.CODEC))
            .xmap(EnchantPlans::new, EnchantPlans::stored);

    public static final SavedDataType<EnchantPlans> TYPE = new SavedDataType<>(
            EnchantmentResistance.id("enchant_plans"), EnchantPlans::new, CODEC, DataFixTypes.LEVEL);

    /** 玩家 UUID 字符串 → 物品注册名 → 方案。 */
    private final Map<String, Map<String, EnchantPlan>> plans = new HashMap<>();

    public EnchantPlans() {
    }

    /** 解码用构造：Codec 解出来的 map 可能是只读的，这里复制成可变结构。 */
    private EnchantPlans(Map<String, Map<String, EnchantPlan>> decoded) {
        if (decoded == null) {
            return;
        }
        for (Map.Entry<String, Map<String, EnchantPlan>> entry : decoded.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue().isEmpty()) {
                continue;
            }
            this.plans.put(entry.getKey(), new HashMap<>(entry.getValue()));
        }
    }

    /** 编码用；编解码器只读，不改内容。 */
    private Map<String, Map<String, EnchantPlan>> stored() {
        return this.plans;
    }

    /**
     * 主世界的数据存储。
     *
     * <p>客户端、或服务端还没起来时返回 null，调用方要照常当成「没有方案」处理。
     */
    public static EnchantPlans get(Level level) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        MinecraftServer minecraftServer = server.getServer();
        if (minecraftServer == null) {
            return null;
        }
        return minecraftServer.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** 该玩家该物品类型的方案；没有就返回 null。 */
    public EnchantPlan get(UUID player, String itemId) {
        if (player == null || itemId == null || itemId.isEmpty()) {
            return null;
        }
        Map<String, EnchantPlan> byItem = this.plans.get(player.toString());
        return byItem == null ? null : byItem.get(itemId);
    }

    /** 测试 / 调试：按物品找一份方案，忽略书组签名。 */
    public EnchantPlan getAny(UUID player, String itemId) {
        if (player == null || itemId == null || itemId.isEmpty()) {
            return null;
        }
        Map<String, EnchantPlan> byItem = this.plans.get(player.toString());
        if (byItem == null) {
            return null;
        }
        for (Map.Entry<String, EnchantPlan> entry : byItem.entrySet()) {
            String key = entry.getKey();
            if (key.equals(itemId) || key.startsWith(itemId + "|")) {
                return entry.getValue();
            }
        }
        return null;
    }

    /** 存一份方案；重复写同键会覆盖（选方案、升阶就是这么更新的）。 */
    public void put(UUID player, String itemId, EnchantPlan plan) {
        if (player == null || itemId == null || itemId.isEmpty() || plan == null) {
            return;
        }
        this.plans.computeIfAbsent(player.toString(), ignored -> new HashMap<>()).put(itemId, plan);
        setDirty();
    }

    /** 删掉该玩家该物品类型的方案；没有记录时什么都不做。 */
    public void remove(UUID player, String itemId) {
        if (player == null || itemId == null || itemId.isEmpty()) {
            return;
        }
        String key = player.toString();
        Map<String, EnchantPlan> byItem = this.plans.get(key);
        if (byItem == null || byItem.remove(itemId) == null) {
            return;
        }
        if (byItem.isEmpty()) {
            this.plans.remove(key);
        }
        setDirty();
    }
}
