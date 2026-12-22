package com.trainingdummy.client.book;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

public final class BookLayout {

    public static final int LINE = 10;
    public static final int BODY = 0x3A2A14;
    public static final int ACCENT = 0x7A3B12;
    public static final int LINK = 0x1F4F8F;
    public static final int MUTED = 0x6E5A3A;
    private static final int BULLET_INDENT = 8;
    private static final int COLUMN_GAP = 6;
    private static final String GLITCH = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789#$%&@!?*+=<>/";
    private static final int[] GLITCH_COLORS = {BODY, 0x8B0000, 0x2B2B2B};

    public sealed interface Element permits Text, Slot, Hotspot, PageRef, Button, Bar {
    }

    public record Text(int x, int y, Component text) implements Element {
    }

    public record Slot(int x, int y, ItemStack stack) implements Element {
    }

    public record Hotspot(int x, int y, int width, int height, String action) implements Element {
    }

    public record PageRef(int right, int y, String docId) implements Element {
    }

    public record Button(int x, int y, int width, int height, Component label, String action) implements Element {
    }

    public record Bar(int x, int y, int width, int height, int color) implements Element {
    }

    private record Word(Component text, String link, boolean glued) {
    }

    public final List<List<Element>> pages = new ArrayList<>();
    public final Map<String, Integer> starts = new HashMap<>();

    private final Font font;
    private final int width;
    private final int height;
    private final Function<String, ItemStack> items;
    private final Set<String> documents;
    private List<Element> page;
    private int y;

    private BookLayout(Font font, int width, int height, Function<String, ItemStack> items, Set<String> documents) {
        this.font = font;
        this.width = width;
        this.height = height;
        this.items = items;
        this.documents = documents;
        this.newPage();
    }

    public static BookLayout book(Font font, int width, int height, Function<String, ItemStack> items,
                                  Set<String> documents, BookMarkdown.Document index, List<BookMarkdown.Document> chapters) {
        BookLayout layout = new BookLayout(font, width, height, items, documents);
        if (index != null) {
            layout.document(index, true);
        }
        layout.contents(chapters);
        for (BookMarkdown.Document chapter : chapters) {
            layout.newPage();
            layout.starts.put(chapter.id(), layout.pages.size() - 1);
            layout.document(chapter, true);
        }
        return layout;
    }

    public static BookLayout page(Font font, int width, int height, Function<String, ItemStack> items,
                                  Set<String> documents, BookMarkdown.Document document, boolean revealed) {
        BookLayout layout = new BookLayout(font, width, height, items, documents);
        layout.document(document, revealed);
        return layout;
    }

    private void newPage() {
        if (this.page != null && this.page.isEmpty()) {
            return;
        }
        this.page = new ArrayList<>();
        this.pages.add(this.page);
        this.y = 0;
    }

    private void ensure(int needed) {
        if (this.y + needed > this.height && !this.page.isEmpty()) {
            this.newPage();
        }
    }

    private void gap(int amount) {
        if (this.y > 0) {
            this.y += amount;
        }
    }

    private void contents(List<BookMarkdown.Document> chapters) {
        if (chapters.isEmpty()) {
            return;
        }
        this.gap(6);
        this.ensure(LINE * 2);
        this.text(List.of(new BookMarkdown.Span(Component.translatable("trainingdummy.book.contents").getString(), true, null)),
                0, ACCENT, "");
        this.y += 2;
        for (BookMarkdown.Document chapter : chapters) {
            this.ensure(LINE + 2);
            this.page.add(new Hotspot(0, this.y - 1, this.width, LINE + 1, "goto:" + chapter.id()));
            this.page.add(new Text(4, this.y, this.title(chapter).copy().withStyle(Style.EMPTY.withColor(BODY))));
            this.page.add(new PageRef(this.width - 4, this.y, chapter.id()));
            this.y += LINE + 2;
        }
    }

    private Component title(BookMarkdown.Document document) {
        if (document.title() != null) {
            return Component.literal(document.title());
        }
        for (BookMarkdown.Block block : document.blocks()) {
            if (block.type() == BookMarkdown.BlockType.ITEM_TITLE) {
                ItemStack stack = this.items.apply(block.value());
                if (!stack.isEmpty()) {
                    return stack.getHoverName();
                }
            }
        }
        return Component.literal(document.id());
    }

    private void document(BookMarkdown.Document document, boolean revealed) {
        String folder = document.folder();
        for (BookMarkdown.Block block : document.blocks()) {
            switch (block.type()) {
                case H1 -> {
                    this.gap(4);
                    this.text(bold(block.spans()), 0, BODY, folder);
                    this.y += 4;
                }
                case H2, H3 -> {
                    this.gap(6);
                    this.ensure(LINE * 2);
                    this.text(bold(block.spans()), 0, ACCENT, folder);
                    this.y += 2;
                }
                case PARAGRAPH -> {
                    this.text(block.spans(), 0, BODY, folder);
                    this.y += 4;
                }
                case BULLET -> {
                    this.ensure(LINE);
                    this.page.add(new Text(1, this.y, Component.literal("•").withStyle(Style.EMPTY.withColor(ACCENT))));
                    this.text(block.spans(), BULLET_INDENT, BODY, folder);
                    this.y += 3;
                }
                case ITEM, ITEM_TITLE -> {
                    ItemStack stack = this.items.apply(block.value());
                    if (!stack.isEmpty()) {
                        boolean title = block.type() == BookMarkdown.BlockType.ITEM_TITLE;
                        this.gap(2);
                        this.ensure(22);
                        this.page.add(new Slot(0, this.y, stack));
                        this.page.add(new Text(24, this.y + 6, stack.getHoverName().copy()
                                .withStyle(Style.EMPTY.withColor(BODY).withBold(title))));
                        this.y += title ? 28 : 26;
                    }
                }
                case ROW -> this.row(block.cells(), folder);
                case SPACER -> this.y += LINE / 2 + 2;
                case CORRUPTED -> this.corrupted(document.id(), Integer.parseInt(block.value()));
                case PAGE_BREAK -> this.newPage();
                case SPOILER -> {
                    if (!revealed) {
                        this.gap(4);
                        this.text(List.of(new BookMarkdown.Span(
                                Component.translatable("trainingdummy.book.spoiler").getString(), false, null)), 0, MUTED, folder);
                        this.y += 6;
                        this.ensure(18);
                        int buttonWidth = Math.max(50, this.font.width(Component.translatable("trainingdummy.book.reveal")) + 16);
                        this.page.add(new Button((this.width - buttonWidth) / 2, this.y, buttonWidth, 16,
                                Component.translatable("trainingdummy.book.reveal"), "reveal:" + document.id()));
                        this.y += 20;
                        return;
                    }
                }
            }
        }
    }

    private void row(List<List<BookMarkdown.Span>> cells, String folder) {
        if (cells.isEmpty()) {
            return;
        }
        int columnWidth = (this.width - COLUMN_GAP * (cells.size() - 1)) / cells.size();
        this.ensure(LINE);
        int rowY = this.y;
        int bottom = this.y;
        for (int i = 0; i < cells.size(); i++) {
            if (cells.get(i).isEmpty()) {
                continue;
            }
            int left = i * (columnWidth + COLUMN_GAP);
            this.y = rowY;
            this.page.add(new Text(left + 1, rowY, Component.literal("•").withStyle(Style.EMPTY.withColor(ACCENT))));
            this.text(cells.get(i), left + BULLET_INDENT, left + columnWidth, BODY, folder);
            bottom = Math.max(bottom, this.y);
        }
        this.y = bottom + 3;
    }

    private void corrupted(String seed, int lines) {
        Random random = new Random(seed.hashCode());
        int space = this.font.width(" ");
        for (int line = 0; line < lines; line++) {
            this.ensure(LINE);
            int x = 0;
            while (x < this.width) {
                if (random.nextInt(5) == 0) {
                    int barWidth = Math.min(8 + random.nextInt(24), this.width - x);
                    this.page.add(new Bar(x, this.y, barWidth, LINE - 1, 0xFF1A1A1A));
                    x += barWidth + space;
                    continue;
                }
                StringBuilder word = new StringBuilder();
                int length = 2 + random.nextInt(6);
                for (int i = 0; i < length; i++) {
                    word.append(GLITCH.charAt(random.nextInt(GLITCH.length())));
                }
                Component text = Component.literal(word.toString()).withStyle(Style.EMPTY
                        .withColor(GLITCH_COLORS[random.nextInt(GLITCH_COLORS.length)])
                        .withObfuscated(random.nextBoolean()));
                int wordWidth = this.font.width(text);
                if (x + wordWidth > this.width) {
                    break;
                }
                this.page.add(new Text(x, this.y, text));
                x += wordWidth + space;
            }
            this.y += LINE;
        }
        this.y += 4;
    }

    private static List<BookMarkdown.Span> bold(List<BookMarkdown.Span> spans) {
        return spans.stream().map(span -> new BookMarkdown.Span(span.text(), true, span.link())).toList();
    }

    private String linkAction(String folder, String href) {
        if (href.startsWith("https://")) {
            return "url:" + href;
        }
        String id = BookMarkdown.resolve(folder, href);
        return this.documents.contains(id) ? "goto:" + id : null;
    }

    private void text(List<BookMarkdown.Span> spans, int indent, int color, String folder) {
        this.text(spans, indent, this.width, color, folder);
    }

    private void text(List<BookMarkdown.Span> spans, int indent, int right, int color, String folder) {
        List<Word> words = new ArrayList<>();
        boolean spaceBefore = true;
        for (BookMarkdown.Span span : spans) {
            String link = span.link() != null ? this.linkAction(folder, span.link()) : null;
            Style style = link != null
                    ? Style.EMPTY.withColor(LINK).withUnderlined(true).withBold(span.bold())
                    : Style.EMPTY.withColor(color).withBold(span.bold());
            String[] parts = span.text().split(" ", -1);
            for (int i = 0; i < parts.length; i++) {
                if (!parts[i].isEmpty()) {
                    words.add(new Word(Component.literal(parts[i]).withStyle(style), link, i == 0 && !spaceBefore));
                }
            }
            spaceBefore = span.text().endsWith(" ");
        }
        if (words.isEmpty()) {
            return;
        }

        int space = this.font.width(" ");
        int x = indent;
        boolean lineStarted = false;
        for (Word word : words) {
            int wordWidth = this.font.width(word.text());
            int before = lineStarted && !word.glued() ? space : 0;
            if (lineStarted && x + before + wordWidth > right) {
                this.y += LINE;
                x = indent;
                before = 0;
                lineStarted = false;
            }
            if (!lineStarted) {
                this.ensure(LINE);
                lineStarted = true;
            }
            x += before;
            this.page.add(new Text(x, this.y, word.text()));
            if (word.link() != null) {
                this.page.add(new Hotspot(x - 1, this.y - 1, wordWidth + 2, LINE, word.link()));
            }
            x += wordWidth;
        }
        this.y += LINE;
    }
}
