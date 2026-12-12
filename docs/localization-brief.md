# 本地化交接说明（0.4.3）

## 一句话

这是一个 Minecraft Fabric 模组《附魔阻力》，玩法已经做完，现在要把**玩家能看到的界面文案**从写死的中文改成可翻译的 lang key，并补英文。物品名、附魔名、成就已经是双语的，不用碰。

## 项目事实

| | |
| --- | --- |
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.169.0+26.3 |
| Java | 25 |
| 构建 | `.\gradlew.bat --offline build`，产物在 `build/libs/enchantment_resistance-<版本>.jar` |
| 自检 | 15 个纯 Java 检查类，`$env:CHECK_MAIN='com.example.enchantmentresistance.<包>.<类>Check'`；`.\gradlew.bat --offline runChecks`（一次跑一个） |
| 游戏内测试 | `.\gradlew.bat --offline runClientGametest`，退出码 0 即通过 |
| 源码 | https://github.com/MiToTTT/enchantment-resistance |

自检类和 `RitualSample` 已经在 `build.gradle` 里用 `exclude '**/*Check.class'` 排除，不会进正式 jar。

## 现状

**已双语**（`src/main/resources/assets/enchantment_resistance/lang/zh_cn.json` 与 `en_us.json`，各 82 个 key，中英对齐）：

- 物品名、方块名、附魔名、成就标题与描述、物品组名
- 现有的 key 命名规范：`gui.enchantment_resistance.board.*`、`enchantment.enchantment_resistance.*`、`itemGroup.enchantment_resistance.*`

**没做**：界面文案全部是 Java 字面量，见 `docs/localization-todo.md`（按文件 + 行号列好了，连带哪些**不要翻**）。

## 任务

### P0 界面文案迁移 + 英文

按这个顺序做，每个文件改完跑一次 build：

1. `src/client/java/.../client/screen/LibraryBoardScreen.java`（委托板，约 39 处）
2. `src/main/java/.../mixin/LecternBlockEntityMixin.java`（讲台系统消息，约 19 处）
3. `src/main/java/.../ritual/RitualType.java`（仪式档位名，18 处）
4. `src/client/java/.../client/screen/EnchantTableScreen.java`（附魔台，6 处）
5. `src/main/java/.../ritual/WeatherType.java`（天气名，4 处）
6. `src/main/java/.../ritual/RitualFailure.java`（失败文本，3 处）
7. 零散：`RitualCost.java`、`KnowledgeBookItem.java`、`EnchantingTableBlockEntityMixin.java`、`EnchantmentResistance.java`（命令输出）、`OpenLecternPayload.java`

改法：

```java
// 改前
extractor.text(this.font, Component.literal("关闭"), x, y, INK, false);

// 改后
extractor.text(this.font, Component.translatable("gui.enchantment_resistance.board.close"), x, y, INK, false);
```

**注意：委托板有个 `boardText(String)` 洗字函数**（去掉颜色码和私有区字符，防止资源包改配色）。原代码是 `Component.literal(boardText(原文))`。改成 `Component.translatable(...)` 后，如果翻译文本也需要洗字，必须对 `getString()` 的结果洗一遍，不能直接丢掉这一步，否则资源包能改板子颜色。

新增 key 建议沿用现有命名：

```
gui.enchantment_resistance.board.close      = Close
gui.enchantment_resistance.board.back       = Back to lectern
gui.enchantment_resistance.board.redo       = Rework
gui.enchantment_resistance.board.reject     = Reject
gui.enchantment_resistance.board.accept     = Commission
gui.enchantment_resistance.message.no_librarian = The library needs a librarian to host rituals
...
```

### P1 向导书双语

`src/main/java/.../GuideBook.java` 是一整本成书，5 页，内容写死在服务端。要做双语：

- 服务端能拿到玩家客户端语言：`ServerPlayer.clientInformation().language()`（返回如 `"zh_cn"` / `"en_us"`）
- 在发书的地方（`EnchantmentResistance.java` 里 `placeItemBackInInventory(GuideBook.create())`）按语言选文本
- 英文草稿在 `docs/guidebook-intro-en.txt`，是旧版正文，需按当前 5 页重译
- 中文正文已由作者定稿，**一个字都不要改**

### P2 不需要做的

- `RitualMaterials.java` 里的 `通用` / `I` / `II` / `III`：内部池标签，代码比对用，不显示
- `*Check.java`、`*GameTest.java`、`RitualSample.java`：开发自检，不进正式 jar，里面的中文是断言消息
- 物品/附魔/成就：已经双语

## 验收

1. `.\gradlew.bat --offline build` 通过
2. 15 个检查类全部退出码 0
3. `runClientGametest` 退出码 0
4. 游戏内把语言切到 English 再切回简体中文，逐页看：附魔台、委托板、仪式记录、天气 tooltip、讲台系统消息，**不能有残留中文，也不能有 `gui.xxx` 这样的原始 key 露出来**
5. 中文模式下文案必须与 0.4.3 逐字一致（作者已定稿）

## 禁区

- 不改玩法数值、仪式成功率、材料权重
- 不改 mixin 的注入点（`src/main/resources/enchantment_resistance.mixins.json`）
- 不改 `zh_cn.json` 里已有 82 个 key 的中文值
- 不动 `build.gradle` 的 jar 排除规则
