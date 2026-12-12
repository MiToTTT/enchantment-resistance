# 本地化待办（0.4.3）

目标：把玩家可见的文案从 Java 字面量搬进 `assets/enchantment_resistance/lang/*.json`，
然后补 `en_us.json` 的英文译文。物品名、附魔名、成就标题已经是双语（82 个 key，中英对齐），不用管。

下面的清单按文件分组，行号对应当前源码。`内部数据` 那一节不要翻，那不是给玩家看的。

## 玩家可见（要迁移）

### `client/java/com/example/enchantmentresistance/client/screen/LibraryBoardScreen.java`

- L92: `关闭`
- L123: `回到讲台`
- L138: `重做`
- L153: `拒绝`
- L156: `委托`
- L311: `书 | 书本`
- L339: `图书馆`
- L342: `讲台 · 村庄知识核心`
- L358: `正在读取…`
- L368: `知识等级`
- L382: `图书馆规模`
- L396: `状态`
- L467: `放入书与笔可记录下本次进行的仪式，仪式会消耗世界中的知识，因此价格会越来越高昂`
- L468: `/ 分隔表示材料可替换`
- L492: `天气亲和：`
- L498: `天气畏惧：`
- L500: `没有天气依赖`
- L505: `晴`
- L506: `雨`
- L507: `雪`
- L508: `雷暴`
- L522: `产物：`
- L524: `仪式档位：`
- L527: `重做×`
- L533: `过于昂贵！`
- L535: `不可再演`
- L537: `可重做`
- L550: `所需：`
- L584: `仪`
- L585: `式`
- L586: `记`
- L587: `录`
- L591: `仪式记录`
- L602: `还没有仪式记录`
- L627: `过于昂贵！`
- L630: `不可再演`
- L667: `委托进行中 · 剩  |  小时`
- L670: `书架不足，积累暂停`
- L675: `已登记 · 积累中  |  天  |  小时`

### `main/java/com/example/enchantmentresistance/mixin/LecternBlockEntityMixin.java`

- L184: `下一条委托出现`
- L310: `不可再演`
- L314: `过于昂贵！`
- L323: `现在的图书馆规模撑不起这一档仪式`
- L328: `图书馆需要一位主持仪式的管理员`
- L350: `村民们开始重做这场仪式……`
- L623: `羊毛`
- L653: `这座讲台还没有被认领为图书馆`
- L658: `图书馆需要一位主持仪式的管理员`
- L663: `现在的图书馆规模撑不起这一档仪式`
- L696: `村民们稍后会将你的委托提上进程……`
- L933: `仪式结束了……`
- L951: `·失败`
- L1018: `附魔金苹果×`
- L1033: `护符`
- L1034: `二次呼吸 III | 二次呼吸 IV`
- L1040: `宝藏`
- L1072: `附魔书×1`
- L1179: `附魔书`

### `main/java/com/example/enchantmentresistance/ritual/RitualType.java`

- L12: `I–II 级附魔`
- L17: `III 级附魔`
- L23: `III–IV 级附魔`
- L28: `V 级附魔`
- L29: `上限 III 的 III 级`
- L35: `上限 V 的 IV 级`
- L36: `满级 III`
- L41: `V 级附魔`
- L48: `V 上限突破 VI`
- L49: `V 上限突破 VII`
- L50: `III 上限突破 IV`
- L51: `护符`
- L52: `二次呼吸 III`
- L53: `二次呼吸 IV`
- L58: `III 上限突破 V`
- L116: `智识之书`
- L120: `附魔金苹果`
- L125: `宝藏附魔`

### `main/java/com/example/enchantmentresistance/GuideBook.java`

- L23: `这是阻力的一部分`
- L30: `我们希望附魔是一件有内容的事。\n\n`
- L31: `既然官方不敢实装那份不够激进的平衡性调整，那我们就自己做。`
- L32: `附魔被拆分进了不同的载体里。\n\n`
- L33: `至于是什么、在哪、怎么用，这些事情就交给你自己慢慢摸索了。`
- L34: `大部分载体都和环境有关。你可以去各种结构里碰碰运气，`
- L35: `也可以把附魔台搬到不同的群系，看看有没有什么发现。\n\n`
- L36: `当然，不是每个地方都有\n\n`
- L37: `有些地方就是没有（`
- L38: `村庄的逻辑完全改了。\n\n`
- L39: `村民们现在对附魔一窍不通，不过或许可以帮你些忙，如果你想，可以打开讲台试试。\n\n`
- L40: `当然，打开讲台需要一本成书或书与笔，就比如你手里这本 : ）`
- L41: `不想玩不用硬玩，这本来就是个口味刁钻的东西。\n\n`
- L42: `但要是哪个整合包作者加进去刁难人，麻烦喷我之前先喷他，谢谢。(^^ゞ)`
- L45: `村庄`

### `client/java/com/example/enchantmentresistance/client/screen/EnchantTableScreen.java`

- L193: `附魔 | 制书`
- L300: `需智识书架 ×`
- L303: `III 阶 · 已满`
- L307: ` 需  |  级`
- L403: `回到附魔页`
- L410: `放入一本书，把它做成这个群系的智识之书`

### `main/java/com/example/enchantmentresistance/EnchantmentResistance.java`

- L102: `16 格内没有可推进的讲台或附魔台`
- L114: `已推进：讲台委托  | 是 | 无`
- L115: `，制书  | 是 | 无`
- L151: `附近没有已注册的图书馆（16 格内）`
- L156: `已把最近的图书馆设为  |  级`
- L204: `附近已经有一座图书馆了`

### `main/java/com/example/enchantmentresistance/ritual/RitualCost.java`

- L259: ` 或 `
- L261: ` 需要 `
- L263: `物品栏里的材料不够：`
- L266: `物品栏里的材料不够`
- L276: `通用`

### `main/java/com/example/enchantmentresistance/ritual/WeatherType.java`

- L10: `晴天`
- L11: `降雨`
- L12: `降雪`
- L13: `雷暴`

### `main/java/com/example/enchantmentresistance/ritual/RitualFailure.java`

- L64: `很抱歉，仪式失败了……我们什么也没保住`
- L65: `很抱歉，仪式失败了……我们也不知道这结果是个什么东西`
- L67: `很抱歉，仪式失败了……这东西我们不敢碰，你自己看吧`

### `main/java/com/example/enchantmentresistance/item/KnowledgeBookItem.java`

- L58: `错误知识`

### `main/java/com/example/enchantmentresistance/mixin/EnchantingTableBlockEntityMixin.java`

- L267: `输出格必须空`

### `main/java/com/example/enchantmentresistance/net/EnchantPlanPayload.java`

- L83: `附魔方案的列表长度不合法: `

### `main/java/com/example/enchantmentresistance/net/OpenLecternPayload.java`

- L12: `返回`

### `main/java/com/example/enchantmentresistance/ritual/CommissionBoard.java`

- L223: `没有等级  |  的仪式`

### `main/java/com/example/enchantmentresistance/ritual/RitualDefinition.java`

- L28: `材料种类只能是 2 或 3：`

### `main/java/com/example/enchantmentresistance/ritual/RitualExecution.java`

- L90: `还没到时间`

### `main/java/com/example/enchantmentresistance/ritual/WeatherAffinity.java`

- L26: `亲和与畏惧不能是同一场天气：`

## 内部数据（不要翻）

- `main/java/com/example/enchantmentresistance/ritual/RitualMaterials.java`：材料池标签（`通用` / `I` / `II` / `III`），只在代码内部比对用

## 向导书

`GuideBook.java` 是一整本成书，内容写死在服务端。要双语的话：
服务端能拿到玩家客户端语言（`ServerPlayer.clientInformation().language()`），
可以按语言发中文版或英文版，英文草稿见 `docs/guidebook-intro-en.txt`（旧版，需要按当前正文重译）。
