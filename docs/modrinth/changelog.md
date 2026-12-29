# 0.5.6

## New

- Chiseled bookshelf automation: the enchanting table takes a plain book from the adjacent chiseled bookshelf (east → south → west → north) and starts crafting by itself; the finished book goes back into the first free shelf slot. Only plain books are taken; products stay in the output slot if the shelves are full.
- 添加了附魔台在进行制书时可以从相邻的雕纹书架中自动拿取白板书以开始制书并放回成品的功能

## 0.5.5

## Fixes

- English commission products no longer glue the enchantment name and level together (`ProtectionIVEnchanted Book` → `Protection IV Enchanted Book`).
- Shorter English status lines on the commission board, so they stop getting cut mid-word.

## Since 0.4.x (first Minecraft 26.3 build)

- Fixed every enchanting table button doing nothing on 26.3 — the left mouse button is `1` under `InputConstants`; the screen was checking for `0`.
- Restored the `Limit Break` and `Transcendence!` item tooltips. 26.3 no longer auto-collects `TooltipProvider` components, so they are added through Fabric's `ItemTooltipCallback`.
- Full English localization: commission board, enchanting table, lectern messages, ritual results, weather, guidebook.
- The guidebook is now bilingual and follows the client language.
- The crafting page shows the site's error rate; above 24 no `+1` or breakthrough rolls happen at all.
- `+1` and breakthrough words only apply to leveled enchantments (no more pointless `Silk Touch +1`).
- Debug commands for testing and screenshots: `/enchantmentresistance debug gear|book|days`.

## Requirements

- Minecraft 26.3
- Fabric Loader 0.20.1+
- Fabric API 0.169.0+26.3
- Java 25

> 0.4.x and earlier supported Minecraft 26.2 (final 26.2 build: 0.3.3).
