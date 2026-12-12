# 附魔阻力（Enchantment Resistance）

让附魔重新成为一件需要探索和积累的事：寻找知识、建立图书馆、接受委托，再通过仪式获取附魔。

- **Minecraft** 26.3 · **Fabric Loader** 0.20.1 · **Java** 25
- 版本：**0.5.5**
- 更新日志：[玩家版](docs/更新日志.md) · [开发版](CHANGELOG.md)
- 详细交接、未验证清单、已知假设：见 [docs/HANDOFF.md](docs/HANDOFF.md)

## 发布包内容

`dist/Enchantment-Resistance-<版本>-<日期>.zip` 里只有：

- `enchantment_resistance-<版本>.jar` —— 装进 `mods/` 的就是它
- `enchantment_resistance-<版本>-sources.jar` —— 对应源码
- `LICENSE`（LGPL-3.0-only）、`README.md`、`CHANGELOG.md`、`更新日志.md`

**它是发布归档，不是完整 Gradle 工程**：不含 `gradlew`、构建脚本和依赖缓存。要重新构建请用完整工程 + Java 25。

## 构建

```
.\gradlew.bat --offline build
```

产物：`build/libs/enchantment_resistance-<版本>.jar`

## 发布

- **历史版本**：工作区根目录 `versions/Enchantment Resistance/<版本>/`，每个版本的 jar / zip 都留一份，索引见 [versions/Enchantment Resistance/README.md](<../../versions/Enchantment Resistance/README.md>)
- 归档命令（先构建；在工程根目录跑）：`powershell -NoProfile -ExecutionPolicy Bypass -File ..\..\tools\archive-version.ps1`
- 当次发布 zip 放 `dist/`，命名 `Enchantment-Resistance-<版本>-<日期>.zip`

## 文档

- `CHANGELOG.md`：各版本新增 / 修复 / 调整
- `docs/HANDOFF.md`：环境、数据来源、已实现内容、未验证清单、已知假设
- `docs/OPTIMIZATION-NOTES-0.1.3.md`：0.1.3 的源码调整、静态核对与构建限制
- `docs/guidebook-intro-en.txt`：向导书引言的英文版留档

## 目录

```
src/main/java        方块 / 物品 / 附魔 / 仪式 / 网络
src/main/resources   数据：配方、战利品、标签、附魔、语言、模型、贴图
src/client/java      界面（附魔台、委托板、讲台按钮）与渲染
src/client/resources 客户端 mixin 配置
dist/                发布 zip
_archive/            历史快照
```
