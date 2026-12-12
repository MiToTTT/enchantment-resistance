package com.example.enchantmentresistance;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 向导书《这是阻力的一部分》：按玩家客户端语言生成五页正文。 */
public final class GuideBook {
    public static final String TITLE = "这是阻力的一部分";
    private static final String EN_TITLE = "A Part of the Resistance";

    private GuideBook() {}

    public static ItemStack create(String language) {
        boolean english = language != null && language.toLowerCase(Locale.ROOT).startsWith("en");
        String title = english ? EN_TITLE : TITLE;
        String author = english ? "Village" : "村庄";
        List<Filterable<Component>> pages = new ArrayList<>();
        if (english) {
            pages.add(page("We want enchanting to be something with substance.\n\n"
                    + "Since the developers won't implement even that not-radical-enough balance change, we'll do it ourselves."));
            pages.add(page("Enchantments have been split across different vessels.\n\n"
                    + "What they are, where to find them, and how to use them — you'll have to discover that for yourself, at your own pace."));
            pages.add(page("Most vessels are tied to their surroundings. Try your luck in various structures, "
                    + "or take your enchanting table to different biomes and see what turns up.\n\n"
                    + "Of course, not every place has something.\n\n"
                    + "Some places just don't ("));
            pages.add(page("Villages work completely differently now.\n\n"
                    + "Villagers don't know anything about enchanting anymore, but they might still be able to help you. "
                    + "If you want, try opening a lectern.\n\n"
                    + "Of course, you'll need a written book or a book and quill to open one — like the one you're holding : )"));
            pages.add(page("No need to force yourself to play if it's not your thing. This has always been a rather niche mod.\n\n"
                    + "But if some modpack author adds it just to make life difficult, please blame them before you come after me. Thanks. (^^ゞ)"));
        } else {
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
        }
        WrittenBookContent content = new WrittenBookContent(Filterable.passThrough(title), author, 0, pages, true);
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, content);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(title)
                .withStyle(net.minecraft.network.chat.Style.EMPTY.withItalic(false)));
        return stack;
    }

    private static Filterable<Component> page(String text) {
        return Filterable.passThrough(Component.literal(text));
    }
}
