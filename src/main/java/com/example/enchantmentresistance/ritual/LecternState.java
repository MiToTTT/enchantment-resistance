package com.example.enchantmentresistance.ritual;

import java.util.Random;
import java.util.function.IntSupplier;

/**
 * 一座讲台的状态。
 *
 * <p>没建立图书馆时是一具**空壳**：不去数书架（扫描回调根本不会被调用）、
 * 不读时间戳、不积累、不准备委托。建立之后这些才存在。
 *
 * <p>这样做的意义不只是逻辑干净——书架扫描是遍历 47×23×47 的方块，
 * 让它在未登记的讲台上也照跑，等于每个空讲台都白白扫一遍世界。
 */
public final class LecternState {

    public enum RegisterResult {
        /** 建立成功。 */
        CREATED,
        /** 范围内已经有图书馆了。 */
        ALREADY_THERE
    }

    private final int x;
    private final int z;
    private LibraryRegistry.Library library;
    private CommissionBoard board;
    private VillageKnowledge knowledge;
    /** 记录扫描被调用的次数，便于测试确认未登记时真的没扫。 */
    private int scanCount;
    /** 上次打开的是哪一页。 */
    private Page page = Page.READ;

    /** 讲台的两页。 */
    public enum Page {
        /** 原版读书页。 */
        READ,
        /** 委托板。 */
        BOARD
    }

    public LecternState(int x, int z) {
        this.x = x;
        this.z = z;
    }

    public boolean isRegistered() {
        return library != null;
    }

    /**
     * 这次打开讲台应该显示哪一页。
     *
     * <p>记住上次的页：上次看的是委托板，下次直接开委托板。
     */
    public Page pageOnOpen() {
        return page;
    }

    /** 切到某一页，并记住它。 */
    public void switchTo(Page target) {
        this.page = target == null ? Page.READ : target;
    }

    public CommissionBoard board() {
        return board;
    }

    public VillageKnowledge knowledge() {
        return knowledge;
    }

    public int scanCount() {
        return scanCount;
    }

    /**
     * 建立图书馆。没登记成功时不会创建任何东西。
     */
    public RegisterResult register(LibraryRegistry registry, long now) {
        if (isRegistered()) {
            return RegisterResult.ALREADY_THERE;
        }
        VillageKnowledge newKnowledge = VillageKnowledge.fresh(now);
        LibraryRegistry.Result result = registry.register(x, z, newKnowledge);
        if (result != LibraryRegistry.Result.CREATED) {
            return RegisterResult.ALREADY_THERE;
        }
        this.knowledge = newKnowledge;
        this.board = CommissionBoard.create(1, now);
        this.library = registry.nearest(x, z);
        return RegisterResult.CREATED;
    }

    /**
     * 每刻调用一次。
     *
     * <p><b>未登记时直接返回</b>：shelfCount 不会被调用，时间也不会被读。
     */
    public void tick(long now, IntSupplier shelfCount, Random random) {
        if (!isRegistered()) {
            return;
        }
        int shelves = shelfCount.getAsInt();
        scanCount++;

        knowledge.advanceTo(now, shelves);
        board.setLibraryOk(LibraryScale.supports(shelves, knowledge.level()));
        board.advanceTo(now, random);
    }
}
