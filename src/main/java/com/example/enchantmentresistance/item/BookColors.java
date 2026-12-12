package com.example.enchantmentresistance.item;

/**
 * 智识之书的类型色：粒子、进度条、提示都用这一套。
 */
public final class BookColors {

    private BookColors() {
    }

    /** 书的 RGB（0xRRGGBB）。 */
    public static int rgbOf(String key) {
        return switch (key == null ? "" : key) {
            case "ocean" -> 0x3A6FA8;
            case "forest" -> 0x3E7A3E;
            case "winter" -> 0x7FC4D9;
            case "desert" -> 0xC9A85A;
            case "badlands" -> 0xB5643A;
            case "nether" -> 0x9B2B2B;
            case "end" -> 0x6A4A9E;
            case "otherworld" -> 0xB08A2E;
            case "deepsea" -> 0x2E6F9E;
            case "jungle" -> 0x2F6B45;
            case "extremecold" -> 0x5FA8C9;
            default -> 0x3A6B3E;
        };
    }

    public static int argbOf(String key) {
        return 0xFF000000 | rgbOf(key);
    }

    /** 按注册顺序的下标取色（客机只知道下标）。 */
    public static int argbAt(int index) {
        return argbOf(KnowledgeBooks.keyAt(index));
    }
}
