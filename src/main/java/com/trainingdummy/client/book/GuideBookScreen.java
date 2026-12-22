package com.trainingdummy.client.book;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GuideBookScreen extends Screen {

    private static final int BORDER = 6;
    private static final int PAD = 10;
    private static final int FOOTER = 22;
    private static final int COVER = 0xFF6B3A1E;
    private static final int COVER_SHADOW = 0xFF3B1F0F;
    private static final int PAPER = 0xFFF3E9D2;
    private static final int RIBBON = 0xFFA8322A;
    private static final int HOVER = 0x40C9A46A;
    private static final Set<String> REVEALED = new HashSet<>();

    private record View(String detail, int spread) {
    }

    private final Deque<View> history = new ArrayDeque<>();
    private Map<String, BookMarkdown.Document> documents = Map.of();
    private BookLayout book;
    private BookLayout current;
    private String detail;
    private int spread;

    private int pageWidth;
    private int bookHeight;
    private int contentWidth;
    private int contentHeight;
    private int top;
    private Button firstButton;
    private Button prevButton;
    private Button nextButton;

    public GuideBookScreen() {
        super(Component.translatable("item.trainingdummy.guide_book"));
    }

    @Override
    protected void init() {
        this.pageWidth = Mth.clamp((this.width - 40) / 2, 110, 180);
        this.bookHeight = Mth.clamp(this.height - 30, 150, 230);
        this.contentWidth = this.pageWidth - PAD * 2;
        this.contentHeight = this.bookHeight - BORDER * 2 - PAD * 2 - FOOTER;
        this.top = (this.height - this.bookHeight) / 2;

        this.documents = BookLibrary.load(this.minecraft.getResourceManager(), this.minecraft.getLanguageManager().getSelected());
        List<BookMarkdown.Document> chapters = this.documents.values().stream()
                .filter(document -> document.parent() == null && !document.id().equals("index"))
                .sorted(Comparator.comparingInt(BookMarkdown.Document::position).thenComparing(BookMarkdown.Document::id))
                .toList();
        this.book = BookLayout.book(this.font, this.contentWidth, this.contentHeight, BookLibrary::item,
                this.documents.keySet(), this.documents.get("index"), chapters);
        this.rebuild();

        int buttonY = this.top + this.bookHeight - BORDER - 24;
        int leftX = this.pageX(0) + PAD - 4;
        this.firstButton = this.addRenderableWidget(Button.builder(Component.literal("<<"), b -> this.first())
                .bounds(leftX, buttonY, 22, 18).build());
        this.prevButton = this.addRenderableWidget(Button.builder(Component.literal("<"), b -> this.previous())
                .bounds(leftX + 24, buttonY, 22, 18).build());
        this.nextButton = this.addRenderableWidget(Button.builder(Component.literal(">"), b -> this.next())
                .bounds(this.pageX(1) + this.pageWidth - PAD - 18, buttonY, 22, 18).build());
        this.refresh();
    }

    private int pageX(int side) {
        return side == 0 ? this.width / 2 - this.pageWidth - 1 : this.width / 2 + 1;
    }

    private int pageY() {
        return this.top + BORDER;
    }

    private int spreads() {
        return Math.max(1, (this.current.pages.size() + 1) / 2);
    }

    private void rebuild() {
        BookMarkdown.Document document = this.detail == null ? null : this.documents.get(this.detail);
        if (document == null) {
            this.detail = null;
            this.current = this.book;
        } else {
            this.current = BookLayout.page(this.font, this.contentWidth, this.contentHeight, BookLibrary::item,
                    this.documents.keySet(), document, REVEALED.contains(this.detail));
        }
        this.spread = Mth.clamp(this.spread, 0, this.spreads() - 1);
    }

    private void refresh() {
        boolean atStart = this.detail == null && this.spread == 0;
        this.firstButton.active = !atStart;
        this.prevButton.active = !atStart;
        this.nextButton.active = this.spread < this.spreads() - 1;
    }

    private void first() {
        this.history.clear();
        this.detail = null;
        this.spread = 0;
        this.rebuild();
        this.refresh();
    }

    private void previous() {
        if (this.spread > 0) {
            this.spread--;
        } else if (this.detail != null) {
            View view = this.history.poll();
            this.detail = view == null ? null : view.detail();
            this.spread = view == null ? 0 : view.spread();
            this.rebuild();
        }
        this.refresh();
    }

    private void next() {
        this.spread = Math.min(this.spread + 1, this.spreads() - 1);
        this.refresh();
    }

    private void open(String id) {
        if (!this.documents.containsKey(id)) {
            return;
        }
        this.history.push(new View(this.detail, this.spread));
        Integer start = this.book.starts.get(id);
        if (start != null) {
            this.detail = null;
            this.spread = start / 2;
        } else if (id.equals("index")) {
            this.detail = null;
            this.spread = 0;
        } else {
            this.detail = id;
            this.spread = 0;
        }
        this.rebuild();
        this.refresh();
    }

    private void run(String action) {
        if (action.startsWith("goto:")) {
            this.open(action.substring(5));
        } else if (action.startsWith("url:")) {
            ConfirmLinkScreen.confirmLinkNow(this, action.substring(4));
        } else if (action.startsWith("reveal:")) {
            REVEALED.add(action.substring(7));
            this.rebuild();
            this.refresh();
        }
    }

    private List<BookLayout.Element> visible(int side) {
        int index = this.spread * 2 + side;
        return index < this.current.pages.size() ? this.current.pages.get(index) : List.of();
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int x0 = this.pageX(0) - BORDER;
        int x1 = this.pageX(1) + this.pageWidth + BORDER;
        int y1 = this.top + this.bookHeight;
        for (int i = 1; i <= 4; i++) {
            graphics.fill(x0 + i, this.top + i, x1 + i, y1 + i, COVER_SHADOW);
        }
        graphics.fill(x0, this.top, x1, y1, COVER);
        for (int side = 0; side < 2; side++) {
            graphics.fill(this.pageX(side), this.pageY(), this.pageX(side) + this.pageWidth, y1 - BORDER, PAPER);
        }
        int ribbonX = this.pageX(1) + this.pageWidth - 24;
        graphics.fill(ribbonX, this.top - 4, ribbonX + 6, this.top + 28, RIBBON);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        for (int side = 0; side < 2; side++) {
            int ox = this.pageX(side) + PAD;
            int oy = this.pageY() + PAD;
            List<BookLayout.Element> elements = this.visible(side);
            for (BookLayout.Element element : elements) {
                if (element instanceof BookLayout.Hotspot h && inside(mouseX, mouseY, ox + h.x(), oy + h.y(), h.width(), h.height())) {
                    graphics.fill(ox + h.x(), oy + h.y(), ox + h.x() + h.width(), oy + h.y() + h.height(), HOVER);
                }
            }
            for (BookLayout.Element element : elements) {
                this.draw(graphics, element, ox, oy, mouseX, mouseY);
            }
            if (this.detail == null) {
                String number = String.valueOf(this.spread * 2 + side + 1);
                int numberX = this.pageX(side) + (this.pageWidth - this.font.width(number)) / 2;
                graphics.text(this.font, number, numberX, this.top + this.bookHeight - BORDER - 18, 0xFF000000 | BookLayout.MUTED, false);
            }
        }
    }

    private void draw(GuiGraphicsExtractor graphics, BookLayout.Element element, int ox, int oy, int mouseX, int mouseY) {
        switch (element) {
            case BookLayout.Text t -> graphics.text(this.font, t.text(), ox + t.x(), oy + t.y(), 0xFF000000 | BookLayout.BODY, false);
            case BookLayout.Slot s -> {
                int x = ox + s.x();
                int y = oy + s.y();
                graphics.fill(x, y, x + 20, y + 20, 0xFF373737);
                graphics.fill(x + 1, y + 1, x + 20, y + 20, 0xFFFFFFFF);
                graphics.fill(x + 1, y + 1, x + 19, y + 19, 0xFF8B8B8B);
                graphics.item(s.stack(), x + 2, y + 2);
                if (inside(mouseX, mouseY, x, y, 20, 20)) {
                    graphics.setTooltipForNextFrame(this.font, s.stack(), mouseX, mouseY);
                }
            }
            case BookLayout.PageRef p -> {
                Integer start = this.book.starts.get(p.docId());
                if (start != null) {
                    String number = String.valueOf(start + 1);
                    graphics.text(this.font, number, ox + p.right() - this.font.width(number), oy + p.y(), 0xFF000000 | BookLayout.MUTED, false);
                }
            }
            case BookLayout.Button b -> {
                int x = ox + b.x();
                int y = oy + b.y();
                boolean hovered = inside(mouseX, mouseY, x, y, b.width(), b.height());
                graphics.fill(x, y, x + b.width(), y + b.height(), 0xFF000000);
                graphics.fill(x + 1, y + 1, x + b.width() - 1, y + b.height() - 1, 0xFFFFFFFF);
                graphics.fill(x + 2, y + 2, x + b.width() - 1, y + b.height() - 1, 0xFF555555);
                graphics.fill(x + 2, y + 2, x + b.width() - 2, y + b.height() - 2, hovered ? 0xFFD6D6E8 : 0xFFC6C6C6);
                graphics.text(this.font, b.label(), x + (b.width() - this.font.width(b.label())) / 2, y + (b.height() - 8) / 2,
                        0xFF2B2B2B, false);
            }
            case BookLayout.Bar r -> graphics.fill(ox + r.x(), oy + r.y(), ox + r.x() + r.width(), oy + r.y() + r.height(), r.color());
            case BookLayout.Hotspot h -> {
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 0) {
            return false;
        }
        for (int side = 0; side < 2; side++) {
            int ox = this.pageX(side) + PAD;
            int oy = this.pageY() + PAD;
            for (BookLayout.Element element : this.visible(side)) {
                String action = null;
                if (element instanceof BookLayout.Hotspot h && inside(event.x(), event.y(), ox + h.x(), oy + h.y(), h.width(), h.height())) {
                    action = h.action();
                } else if (element instanceof BookLayout.Button b && inside(event.x(), event.y(), ox + b.x(), oy + b.y(), b.width(), b.height())) {
                    action = b.action();
                }
                if (action != null) {
                    this.run(action);
                    return true;
                }
            }
        }
        return false;
    }
}
