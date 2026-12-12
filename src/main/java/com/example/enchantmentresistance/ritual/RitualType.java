package com.example.enchantmentresistance.ritual;

/**
 * 八档仪式。档位本身就是仪式的种类：权重、占比、产物列表都在这里。
 *
 * <p>占比是在同一等级内的分配比例。产物列表内部再平分。
 */
public enum RitualType {

    /** I 级 · 主体档。 */
    TIER1_MAIN(1, 20, 80, new ProductOption[]{
            ProductOption.enchant("I–II 级附魔", 1, 2)
    }),

    /** I 级 · 小概率档。 */
    TIER1_RARE(1, 30, 20, new ProductOption[]{
            ProductOption.enchant("III 级附魔", 3, 3, 3, 0),
            ProductOption.knowledgeBook()
    }),

    /** II 级 · 主体档。 */
    TIER2_MAIN(2, 60, 80, new ProductOption[]{
            ProductOption.enchant("III–IV 级附魔", 3, 4, 4, 0)
    }),

    /** II 级 · 小概率档。 */
    TIER2_RARE(2, 80, 20, new ProductOption[]{
            ProductOption.enchant("V 级附魔", 5, 5, 5, 0),
            ProductOption.enchant("上限 III 的 III 级", 3, 3, 3, 3),
            ProductOption.knowledgeBook()
    }),

    /** III 级 · 保底档。 */
    TIER3_GUARANTEED(3, 120, 25, new ProductOption[]{
            ProductOption.enchant("上限 V 的 IV 级", 4, 4, 4, 0),
            ProductOption.enchant("满级 III", 3, 3, 3, 3)
    }),

    /** III 级 · 一般档。 */
    TIER3_COMMON(3, 150, 25, new ProductOption[]{
            ProductOption.enchant("V 级附魔", 5, 5, 5, 0),
            ProductOption.goldenApple(),
            ProductOption.knowledgeBook()
    }),

    /** III 级 · 稀有档。 */
    TIER3_RARE(3, 180, 25, new ProductOption[]{
            ProductOption.enchantBreakthrough("V 上限突破 VI", 6, 6, 5, 5),
            ProductOption.enchantBreakthrough("V 上限突破 VII", 7, 7, 5, 5),
            ProductOption.enchantBreakthrough("III 上限突破 IV", 4, 4, 3, 3),
            ProductOption.enchant("护符", 0, 0),
            ProductOption.enchant("二次呼吸 III", 0, 0),
            ProductOption.enchant("二次呼吸 IV", 0, 0)
    }),

    /** III 级 · 最稀有档。 */
    TIER3_LEGENDARY(3, 200, 25, new ProductOption[]{
            ProductOption.enchantBreakthrough("III 上限突破 V", 5, 5, 3, 3),
            ProductOption.treasure()
    });

    private final int tier;
    private final int weight;
    private final int sharePercent;
    private final ProductOption[] products;

    RitualType(int tier, int weight, int sharePercent, ProductOption[] products) {
        this.tier = tier;
        this.weight = weight;
        this.sharePercent = sharePercent;
        this.products = products;
    }

    public int tier() {
        return tier;
    }

    /** 需求总权重的基准值；附魔金苹果那档按颗数另算。 */
    public int weight() {
        return weight;
    }

    /** 同一等级内这一档占的百分比。 */
    public int sharePercent() {
        return sharePercent;
    }

    public ProductOption[] products() {
        return products.clone();
    }

    /** 某种产物的定义。附魔类带上等级范围，其余为 null。 */
    public record ProductOption(ProductKind kind, String label, int minLevel, int maxLevel,
                                int minVanilla, int maxVanilla, boolean breakthrough) {

        /** 不限原版上限，出等级时会被钳到原版上限。 */
        public static ProductOption enchant(String label, int minLevel, int maxLevel) {
            return new ProductOption(ProductKind.ENCHANTED_BOOK, label, minLevel, maxLevel, 0, 0, false);
        }

        /** 限定原版上限区间；等级会被钳到该附魔的原版上限。 */
        public static ProductOption enchant(String label, int minLevel, int maxLevel,
                                            int minVanilla, int maxVanilla) {
            return new ProductOption(ProductKind.ENCHANTED_BOOK, label, minLevel, maxLevel,
                    minVanilla, maxVanilla, false);
        }

        /** 突破档：允许超过原版上限，不钳等级。 */
        public static ProductOption enchantBreakthrough(String label, int minLevel, int maxLevel,
                                                        int minVanilla, int maxVanilla) {
            return new ProductOption(ProductKind.ENCHANTED_BOOK, label, minLevel, maxLevel,
                    minVanilla, maxVanilla, true);
        }

        public static ProductOption knowledgeBook() {
            return new ProductOption(ProductKind.KNOWLEDGE_BOOK, "智识之书", 0, 0, 0, 0, false);
        }

        public static ProductOption goldenApple() {
            return new ProductOption(ProductKind.GOLDEN_APPLE, "附魔金苹果", 0, 0, 0, 0, false);
        }

        /** 宝藏附魔：本质仍是附魔书，单独标出来方便显示。 */
        public static ProductOption treasure() {
            return new ProductOption(ProductKind.ENCHANTED_BOOK, "宝藏附魔", 0, 0, 0, 0, false);
        }

        public boolean hasLevels() {
            return maxLevel > 0;
        }
    }
}
