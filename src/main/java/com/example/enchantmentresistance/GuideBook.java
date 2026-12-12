package com.example.enchantmentresistance;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.List;

/**
 * 向导书《这是阻力的一部分》：引言由作者提供（中文版）。
 *
 * <p>成书的内容是固定组件、不能按玩家语言切换；英文版留档在
 * {@code GuideBook-intro-en.txt}，等以后有本地化书籍界面时再用。
 *
 * <p>正文一个字节都不删：按段落拆页，宁可多翻页也不截断。
 */
public final class GuideBook {

    public static final String TITLE = "这是阻力的一部分";

    private GuideBook() {
    }

    public static ItemStack create() {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(page("我们希望附魔是一件有内容的事。\n\n"
                + "既然官方不敢实装那份不够激进的平衡性调整，那我们就自己做。"));
        pages.add(page("附魔被拆分进了不同的载体里。\n\n"
                + "至于是什么、在哪、怎么用，这些事情就交给你自己慢慢摸索了。"));
        pages.add(page("大部分载体都和环境有关。你可以去各种结构里碰碰运气，"
                + "也可以把附魔台搬到不同的群系，看看有没有什么发现。\n\n"
                + "当然，不是每个地方都有\n\n"
                + "有些地方就是没有（"));
        pages.add(page("村庄的逻辑完全改了。\n\n"
                + "村民们现在对附魔一窍不通，不过或许可以帮你些忙，如果你想，可以打开讲台试试。\n\n"
                + "当然，打开讲台需要一本成书或书与笔，就比如你手里这本 : ）"));
        pages.add(page("不想玩不用硬玩，这本来就是个口味刁钻的东西。\n\n"
                + "但要是哪个整合包作者加进去刁难人，麻烦喷我之前先喷他，谢谢。(^^ゞ)"));

        WrittenBookContent content = new WrittenBookContent(
                Filterable.passThrough(TITLE), "村庄", 0, pages, true);
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, content);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(TITLE)
                .withStyle(net.minecraft.network.chat.Style.EMPTY.withItalic(false)));
        return stack;
    }

    private static Filterable<Component> page(String text) {
        return Filterable.passThrough(Component.literal(text));
    }
}
