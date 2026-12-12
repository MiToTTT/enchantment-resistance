package com.example.enchantmentresistance;

public class GladiatorAttackContext {

    private static final ThreadLocal<Boolean> SUPPRESS =
            ThreadLocal.withInitial(() -> false);

    public static void beginAttack(boolean suppress) {
        SUPPRESS.set(suppress);
    }

    public static boolean isSuppressed() {
        return SUPPRESS.get();
    }

    public static void endAttack() {
        SUPPRESS.remove();
    }
}