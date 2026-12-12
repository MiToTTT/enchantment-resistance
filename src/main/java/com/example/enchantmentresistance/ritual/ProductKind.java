package com.example.enchantmentresistance.ritual;

/**
 * 仪式能产出的三类东西。
 *
 * <p>刚需（必交的那件东西）跟着产物走，不占 2–3 种材料的名额。
 */
public enum ProductKind {

    /** 附魔书。含宝藏附魔与突破上限的那些变体，本质上还是附魔书。 */
    ENCHANTED_BOOK("enchanted_book", "book", 1),

    /** 智识之书。 */
    KNOWLEDGE_BOOK("knowledge_book", "book", 1),

    /** 附魔金苹果。数量 1–5 颗，每颗 40 点权重，刚需按颗数交金苹果。 */
    GOLDEN_APPLE("golden_apple", "golden_apple", 0);

    private final String id;
    private final String essentialItem;
    private final int fixedEssentialCount;

    ProductKind(String id, String essentialItem, int fixedEssentialCount) {
        this.id = id;
        this.essentialItem = essentialItem;
        this.fixedEssentialCount = fixedEssentialCount;
    }

    public String id() {
        return id;
    }

    /** 刚需物品的 id。 */
    public String essentialItem() {
        return essentialItem;
    }

    /** 固定刚需数量；0 表示数量要另算（附魔金苹果按产出颗数）。 */
    public int fixedEssentialCount() {
        return fixedEssentialCount;
    }

    public boolean essentialScalesWithOutput() {
        return fixedEssentialCount == 0;
    }
}
