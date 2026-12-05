package com.trainingdummy.client.book;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BookMarkdown {

    public enum BlockType { H1, H2, H3, PARAGRAPH, BULLET, ITEM, ITEM_TITLE, ROW, SPACER, CORRUPTED, PAGE_BREAK, SPOILER }

    public record Span(String text, boolean bold, String link) {
    }

    public record Block(BlockType type, List<Span> spans, String value, List<List<Span>> cells) {

        public Block(BlockType type, List<Span> spans, String value) {
            this(type, spans, value, List.of());
        }
    }

    public record Document(String id, String title, String parent, int position, String requires, List<Block> blocks) {

        public String folder() {
            int slash = this.id.lastIndexOf('/');
            return slash < 0 ? "" : this.id.substring(0, slash);
        }
    }

    private static final Pattern INLINE = Pattern.compile("\\*\\*(.+?)\\*\\*|\\[(.+?)]\\((.+?)\\)|`(.+?)`");
    private static final Pattern ITEM_IMAGE = Pattern.compile("<ItemImage\\s+id=\"([^\"]+)\"");
    private static final Pattern CORRUPTED = Pattern.compile("<Corrupted(?:\\s+lines=\"(\\d+)\")?");
    private static final Pattern TABLE_DIVIDER = Pattern.compile("[|\\s:-]+");

    public static Document parse(String id, String source) {
        List<String> lines = source.replace("\r", "").lines().toList();
        Map<String, String> meta = new HashMap<>();
        int i = 0;
        if (!lines.isEmpty() && lines.get(0).trim().equals("---")) {
            for (i = 1; i < lines.size() && !lines.get(i).trim().equals("---"); i++) {
                String line = lines.get(i).trim();
                int colon = line.indexOf(':');
                if (colon > 0) {
                    meta.put(line.substring(0, colon).trim(), unquote(line.substring(colon + 1).trim()));
                }
            }
            i++;
        }

        boolean spoiler = "true".equalsIgnoreCase(meta.get("spoiler"));
        String title = meta.get("title");
        List<Block> blocks = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        BlockType textType = BlockType.PARAGRAPH;

        for (; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            boolean bullet = line.startsWith("- ") || line.startsWith("* ");
            boolean special = line.isEmpty() || bullet || line.startsWith("#") || line.startsWith("<") || line.startsWith("|")
                    || line.equals("---");
            if (!special && text.length() > 0) {
                text.append(' ').append(line);
                continue;
            }
            flush(blocks, text, textType);
            textType = BlockType.PARAGRAPH;
            if (line.isEmpty() || line.equals("---")) {
                continue;
            }
            if (bullet) {
                textType = BlockType.BULLET;
                text.append(line.substring(2).trim());
            } else if (line.startsWith("#")) {
                int level = 0;
                while (level < line.length() && line.charAt(level) == '#') {
                    level++;
                }
                String heading = line.substring(level).trim();
                Matcher headingItem = ITEM_IMAGE.matcher(heading);
                if (headingItem.find()) {
                    blocks.add(new Block(BlockType.ITEM_TITLE, List.of(), headingItem.group(1)));
                    continue;
                }
                if (level == 1 && title == null) {
                    title = heading;
                }
                BlockType type = level == 1 ? BlockType.H1 : level == 2 ? BlockType.H2 : BlockType.H3;
                blocks.add(new Block(type, spans(heading), null));
                if (spoiler && level >= 2) {
                    blocks.add(new Block(BlockType.SPOILER, List.of(), null));
                    spoiler = false;
                }
            } else if (line.startsWith("<")) {
                Matcher item = ITEM_IMAGE.matcher(line);
                if (item.find()) {
                    blocks.add(new Block(BlockType.ITEM, List.of(), item.group(1)));
                } else if (line.startsWith("<PageBreak")) {
                    blocks.add(new Block(BlockType.PAGE_BREAK, List.of(), null));
                } else if (line.startsWith("<br") || line.equals("</>")) {
                    blocks.add(new Block(BlockType.SPACER, List.of(), null));
                } else {
                    Matcher corrupted = CORRUPTED.matcher(line);
                    if (corrupted.lookingAt()) {
                        blocks.add(new Block(BlockType.CORRUPTED, List.of(), corrupted.group(1) == null ? "6" : corrupted.group(1)));
                    }
                }
            } else if (line.startsWith("|")) {
                if (!TABLE_DIVIDER.matcher(line).matches()) {
                    List<List<Span>> cells = new ArrayList<>();
                    String[] parts = line.split("\\|", -1);
                    for (int c = 1; c < parts.length; c++) {
                        if (c < parts.length - 1 || !parts[c].isBlank()) {
                            cells.add(spans(parts[c].trim()));
                        }
                    }
                    blocks.add(new Block(BlockType.ROW, List.of(), null, cells));
                }
            } else {
                text.append(line);
            }
        }
        flush(blocks, text, textType);

        int position = Integer.MAX_VALUE;
        try {
            position = Integer.parseInt(meta.getOrDefault("position", ""));
        } catch (NumberFormatException ignored) {
        }
        String parent = meta.get("parent");
        if (parent != null && parent.endsWith(".md")) {
            parent = parent.substring(0, parent.length() - 3);
        }
        return new Document(id, title, parent, position, meta.get("requires"), blocks);
    }

    public static String resolve(String folder, String href) {
        int hash = href.indexOf('#');
        String path = hash < 0 ? href : href.substring(0, hash);
        if (path.endsWith(".md")) {
            path = path.substring(0, path.length() - 3);
        }
        List<String> parts = new ArrayList<>();
        String full = path.startsWith("/") || folder.isEmpty() ? path : folder + "/" + path;
        for (String part : full.split("/")) {
            if (part.equals("..")) {
                if (!parts.isEmpty()) {
                    parts.remove(parts.size() - 1);
                }
            } else if (!part.isEmpty() && !part.equals(".")) {
                parts.add(part);
            }
        }
        return String.join("/", parts);
    }

    private static void flush(List<Block> blocks, StringBuilder text, BlockType type) {
        if (text.length() > 0) {
            blocks.add(new Block(type, spans(text.toString()), null));
            text.setLength(0);
        }
    }

    private static List<Span> spans(String text) {
        List<Span> spans = new ArrayList<>();
        Matcher matcher = INLINE.matcher(text);
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                spans.add(new Span(text.substring(last, matcher.start()), false, null));
            }
            if (matcher.group(1) != null) {
                spans.add(new Span(matcher.group(1), true, null));
            } else if (matcher.group(2) != null) {
                spans.add(new Span(matcher.group(2), false, matcher.group(3)));
            } else {
                spans.add(new Span(matcher.group(4), false, null));
            }
            last = matcher.end();
        }
        if (last < text.length()) {
            spans.add(new Span(text.substring(last), false, null));
        }
        return spans;
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"") || value.startsWith("'") && value.endsWith("'"))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private BookMarkdown() {
    }
}
