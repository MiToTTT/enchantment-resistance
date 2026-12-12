package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.List;

/**
 * 图书馆注册表。
 *
 * <p>规则来自早前讨论：
 * <ul>
 *   <li>讲台里放一个「建立图书馆」按钮，按下才成为图书馆</li>
 *   <li>建立时按**村庄半径**检索，范围内已经有图书馆就失败，界面上只说一句「该区域已有图书馆」</li>
 *   <li>知识等级**存在讲台身上**，同一个村庄取最高的那座</li>
 * </ul>
 */
public final class LibraryRegistry {

    /** 判定用的村庄半径（水平）。原版的村庄半径是固定值，这里先按 32 块。 */
    /** 与原版村庄半径一致。 */
    public static final int VILLAGE_RADIUS = 128;

    /** 一座已登记的图书馆。 */
    public static final class Library {
        private final int x;
        private final int z;
        private VillageKnowledge knowledge;

        Library(int x, int z, VillageKnowledge knowledge) {
            this.x = x;
            this.z = z;
            this.knowledge = knowledge;
        }

        public int x() {
            return x;
        }

        public int z() {
            return z;
        }

        public VillageKnowledge knowledge() {
            return knowledge;
        }
    }

    /** 建立结果。 */
    public enum Result {
        /** 建立成功。 */
        CREATED,
        /** 范围内已经有图书馆了。 */
        ALREADY_THERE
    }

    private final List<Library> libraries = new ArrayList<>();

    /**
     * 尝试在 (x, z) 建立图书馆。
     *
     * @return 成功时登记并返回 CREATED；范围内已有则返回 ALREADY_THERE，且不做任何改动
     */
    public Result register(int x, int z, VillageKnowledge knowledge) {
        if (nearest(x, z) != null) {
            return Result.ALREADY_THERE;
        }
        libraries.add(new Library(x, z, knowledge));
        return Result.CREATED;
    }

    /** 调试：把某座图书馆的等级直接改掉。 */
    public boolean setLevelAt(int x, int z, int level, long now) {
        for (Library library : this.libraries) {
            if (library.x == x && library.z == z) {
                library.knowledge = VillageKnowledge.of(level, 0, now);
                return true;
            }
        }
        return false;
    }

    /** 拆掉讲台时删掉它的登记；返回是否删了。 */
    public boolean removeAt(int x, int z) {
        return this.libraries.removeIf(library -> library.x == x && library.z == z);
    }

    /** 找范围内最近的一座图书馆；没有返回 null。 */
    public Library nearest(int x, int z) {
        Library best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Library library : libraries) {
            int distance = Math.max(Math.abs(library.x - x), Math.abs(library.z - z));
            if (distance <= VILLAGE_RADIUS && distance < bestDistance) {
                best = library;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** 同一个村庄（以该点为中心）的知识等级取最高。 */
    public int bestLevelNear(int x, int z) {
        int best = 0;
        for (Library library : libraries) {
            int distance = Math.max(Math.abs(library.x - x), Math.abs(library.z - z));
            if (distance <= VILLAGE_RADIUS) {
                best = Math.max(best, library.knowledge().level());
            }
        }
        return best;
    }

    /** 拆除一座讲台：注销它，但不影响其他图书馆。 */
    public void unregister(Library library) {
        libraries.remove(library);
    }

    public List<Library> libraries() {
        return List.copyOf(libraries);
    }
}
