package com.example.enchantmentresistance.item;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 智识之书。
 *
 * <p>九本群系书 + 四本变体（深海 / 丛林 / 极寒 / 异界），共十三本。每本都是一个独立物品，
 * 这样才能各自有自己的贴图和名字；共用一个物品再按组件换贴图在 26.2 里要走物品模型的分支，不划算。
 */
public final class KnowledgeBooks {

    /** 书本 id → 物品。顺序就是注册顺序。 */
    private static final Map<String, Item> BOOKS = new LinkedHashMap<>();

    private KnowledgeBooks() {
    }

    /** 注册全部书；在模组初始化时调用一次。 */
    public static void register() {
        create("ocean", Rarity.COMMON);
        create("forest", Rarity.COMMON);
        create("winter", Rarity.COMMON);
        create("desert", Rarity.COMMON);
        create("badlands", Rarity.COMMON);
        create("nether", Rarity.UNCOMMON);
        create("end", Rarity.UNCOMMON);
        create("cave", Rarity.COMMON);
        create("swamp", Rarity.COMMON);
        create("otherworld", Rarity.RARE);
        create("deepsea", Rarity.UNCOMMON);
        create("jungle", Rarity.UNCOMMON);
        create("extremecold", Rarity.UNCOMMON);
    }

    private static Item create(String key, Rarity rarity) {
        String name = "knowledge_book_" + key;
        Identifier id = EnchantmentResistance.id(name);
        // 26.2 起，物品在构造前必须先知道自己的 id，否则 Item 的构造函数会抛
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);

        Item item = Registry.register(
                BuiltInRegistries.ITEM,
                id,
                new KnowledgeBookItem(key, new Item.Properties()
                        .setId(itemKey)
                        .rarity(rarity)
                        .stacksTo(1))
        );
        BOOKS.put(key, item);
        return item;
    }

    /** 全部已注册的书，按注册顺序。 */
    public static List<Item> all() {
        return new ArrayList<>(BOOKS.values());
    }

    public static Map<String, Item> byKey() {
        return Map.copyOf(BOOKS);
    }

    /** 这件物品是不是智识之书。 */
    public static boolean isKnowledgeBook(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return BOOKS.containsValue(stack.getItem());
    }

    /** 从物品反查书的工作台条目；不是书返回 null。 */
    public static String keyOf(ItemStack stack) {
        if (stack != null && stack.getItem() instanceof KnowledgeBookItem book) {
            return book.key();
        }
        return null;
    }

    /** 按 id 取书；没有返回 null。 */
    public static Item get(String key) {
        return BOOKS.get(key);
    }

    /** 按注册顺序取第 index 本的 id；越界返回 null。 */
    public static String keyAt(int index) {
        List<String> keys = new ArrayList<>(BOOKS.keySet());
        return index >= 0 && index < keys.size() ? keys.get(index) : null;
    }
}
