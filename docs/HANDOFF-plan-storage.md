# 附魔方案存储重构 — 交接

> 这条对话在我这边已经不稳定（推理反复退化成复读），所以把上下文落到文件里，换一条新对话继续。

## 一、目标（已定，不要再改）

- 附魔方案**不再存于装备的数据组件**，改为**世界级持久化管理器**。
- 身份键：**（玩家 UUID，物品注册名）**，策略 A：同类型共享、不同玩家隔离。
- 每位玩家独立；完成附魔只清自己的记录，不影响他人。
- **服务端权威**：生成、读取、合法性校验、升级、执行、清除都在服务端；客户端只展示与提交请求。
- 新增 **S2C 同步**：只向当前操作玩家发送其方案；客户端不得作为方案来源。
- 随机性：方案**生成时真随机**（附魔种类、等级总和、等级分配、其他提升都不能固定）；**未完成期间稳定**；**完成之后清除，下次生成全新随机**。
- 取放、换同类型装备、换附魔台、破坏/重建附魔台、退出重进世界，都**不得刷新**方案。
- 不得把随机结果简化为固定种子或固定等级；不得改现有生成规则/权重/数值。

## 二、当前代码状态

### 已修（构建通过，jar `build/libs/enchantment_resistance-0.1.3.jar`）
- `PlanGenerator`：候选配对过滤 `exclusiveSet`（保护系等互斥）。
- `EnchantingTableBlockEntityMixin#scanErrorKnowledge`：7×7 区块、每块 `DominantBiome`、与中心块主群系无共同群系 tag → +2%，上限 96%，下界/末地归零。
- `ProductionRolls#goodWords`：每种附魔独立 12%（一本每种最多一条）；无等级附魔（上限 1）不判突破。
- `KnowledgeContext`：boosts 改为 `Map<String,Integer>`，两本书同种附魔叠加；`PlanService.confirm` 用 `boostCount`。
- 恶地之书加入 `minecraft:sweeping_edge`（`KnowledgeBookLines`、中英 lang、`mapping.json`）。

### 本轮未全量重跑
- `build` 通过；`ProductionRollsCheck` 单独通过；**14 个自检与 gametest 需要重跑一遍**再交付。

### 本次重构尚未动一行代码
- `PlanService`、`EnchantTableMenu`、`EnchantTableScreen`、`ModComponents`、测试类都保持原样。
- 所以当前状态是干净的，不存在半新半旧。

## 三、待实现（按顺序）

1. **`EnchantPlans extends SavedData`**（新文件，`enchant` 包）
   - Codec：`Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, EnchantPlan.CODEC))`，外层键玩家 UUID 字符串，内层键物品注册名。
   - 方法：`get(UUID, String)` / `put(...)` / `remove(...)`；`setDirty()`。
   - 世界级：`level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE)`（**不要**用当前维度，否则多维度不共享）。
   - 清理策略：完成即删；暂不做“长期无效”清理，等验收后再说。
2. **`PlanService`**
   - `ensure(...)`：按 (player, itemId) 查管理器，有则返回 false，无则真随机生成并保存；**去掉** `gear.set(ENCHANT_PLAN, ...)`。
   - `handle(...)`：从管理器取方案；`confirm` 完成后 `remove(player, itemId)`。
   - 删除对 `ModComponents.ENCHANT_PLAN` 的所有使用。
3. **`EnchantTableMenu`**
   - `plan()`：服务端从管理器取；客户端读新增的 `clientPlan` 字段。
   - 客户端 `clientPlan` 由同步包写入；提供 setter 供接收端调用。
4. **同步**
   - 新 `EnchantPlanPayload`（`CustomPacketPayload`，`FriendlyByteBuf` 手动读写方案：candidates/ chosen/ options/entries），参考 `net/LecternPosPayload`。
   - 注册：`PayloadTypeRegistry.playS2C().register(TYPE, CODEC)`；客户端 `ClientPlayNetworking.registerGlobalReceiver`，写入当前打开的 `EnchantTableMenu.clientPlan`。
   - 触发：方案生成/更新/清除后，服务端向 `owner` 发送。
5. **测试同步改**
   - `EnchantLiveGameTest`、`EnchantScreenGameTest` 目前直接 `gear.set(ENCHANT_PLAN, new EnchantPlan(...))`，要改成走管理器或测试辅助方法。
6. **验收**（用户给的 14 项，摘要）：取放不变、换同类型不变、换类型独立、两玩家独立、换台不变、破坏重建不丢、重载不丢、完成清除、下次全新随机、多台不串、多人各自隔离、伪造客户端被拒。

## 四、26.2 API 备忘

- `SavedDataType<T>(Identifier id, Supplier<T> constructor, Codec<T> codec, DataFixTypes type)`；`SavedDataStorage.computeIfAbsent(SavedDataType<T>)`。
- `ServerLevel.getDataStorage()` 返回 `SavedDataStorage`（按维度）；世界级放主世界。
- `EnchantPlan.CODEC` 已存在；`EnchantPlan` 是 record（candidates / chosen / options）。
- `Player.getEnchantmentSeed()` 存在（本次不用种子，此条仅备忘）。
- `Fetchable`/payload 样例：`net/LecternPosPayload`；注册见 `EnchantmentResistance`（`PayloadTypeRegistry`）与 `EnchantmentResistanceClient`。
- 屏：`EnchantTableScreen` 用 `this.menu.plan()`；菜单：`EnchantTableMenu.plan()` 现读槽 2 的组件。

## 五、注意事项

- 先加 S2C，再删组件；否则客户端 UI 会直接空。
- 完成附魔的清除放在 `handle` 的 20–22 分支，只清 (player, itemId)。
- 不要用固定种子；生成用 `RandomSource`（`level.getRandom()` 或 `RandomSource.create()`）。
- 别把方案放回 BlockEntity，也别放进按维度存储的 SavedData。
