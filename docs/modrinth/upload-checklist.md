# Modrinth 上传清单

上传前先把下面每一项对一遍。`[x]` 是已经准备好的，`[ ]` 是要你补的。

## 项目级（Create a project）

| 字段 | 填什么 | 状态 |
| --- | --- | --- |
| Name | `附魔阻力` | 可直接填 |
| Slug | `enchantment-resistance`（自动生成即可） | — |
| Summary | `Enchanting shouldn't be a slot machine. Collect knowledge books, build libraries, run village rituals — and break the vanilla enchantment ceiling.` | — |
| Summary（中文） | `附魔不该是老虎机：收集智识之书、建立图书馆、接村民委托、跑仪式，还要打破原版附魔上限。` | — |
| Description | 英文正文用 [description.md](description.md)，中文版用 [description.zh.md](description.zh.md)。Modrinth 支持多语言，建议英文设为默认。 | 已写好 |
| Categories | `magic`、`equipment`、`game-mechanics` | — |
| Loaders | `Fabric` | — |
| Environment | **两者皆需**（Both required）——注册了方块/物品/附魔/数据组件，两端必须都装，否则连接时注册表不一致 | — |
| License | `LGPL-3.0-only` | 需要源码链接（仓库建好后填） |
| Icon | [icon-512.png](icon-512.png)（512×512，37 KB） | 已生成 |
| Source link | `https://github.com/MiToTTT/enchantment-resistance` | 已公开 |
| Issues link | `https://github.com/MiToTTT/enchantment-resistance/issues` | 已公开 |
| Gallery | 至少 3 张游戏内截图：附魔台（两格书槽 + 词条）、图书馆委托板、仪式结果 / 成就页 | **待补** |

截图建议尺寸 1920×1080 或 1280×720，Modrinth 会自己压。

## 版本级（Create version，0.5.5）

| 字段 | 填什么 |
| --- | --- |
| Name | `0.5.5` |
| Version number | `0.5.5` |
| Release channel | `Release`（功能完整、26.3 上验证过；之后大改再开 Beta） |
| Loaders | `Fabric` |
| Game versions | `26.3` |
| Dependencies | `Fabric API`（required）；`Fabric Loader` 由加载器字段表达 |
| Changelog | [changelog-0.5.5.md](changelog-0.5.5.md) |

上传文件：

- 主文件：`Mods\Enchantment Resistance\build\libs\enchantment_resistance-0.5.5.jar`
- 附加文件：`enchantment_resistance-0.5.5-sources.jar`（Modrinth 允许在同一版本挂多个文件，标记为非主文件）

## 发布前最后检查

- [x] `fabric.mod.json`：`minecraft: "~26.3"`、`fabricloader: ">=0.20.1"`、`fabric-api: "*"`、`license`、`icon`、`authors`
- [x] jar 里不含 `*Check` / `RitualSample` 等开发自检类
- [x] 图标方形、小于 256 KiB
- [x] 许可证文件随 jar 打包（`LICENSE_enchantment_resistance`）
- [ ] 进游戏实测一遍再传（尤其 26.3 上客户端能进、附魔台/委托板能开）
- [ ] 截图
- [ ] 源代码仓库 URL（可选）

## 文件在哪

```
docs\modrinth\description.md        英文正文（Markdown）
docs\modrinth\description.zh.md     中文正文（Markdown）
docs\modrinth\changelog-0.5.5.md    版本更新日志
docs\modrinth\icon-512.png          512×512 图标
build\libs\enchantment_resistance-0.5.5.jar          主文件
build\libs\enchantment_resistance-0.5.5-sources.jar  附加文件
```
