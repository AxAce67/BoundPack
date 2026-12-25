package sh.aki.boundpack.i18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * MiniMessage templates from {@code lang/messages_<lang>.properties}. Files with the same name in the
 * plugin folder override single keys. {@code {0}} style arguments are inserted as placeholders, so
 * plain strings cannot inject tags and components keep their formatting.
 */
public final class Messages {

    public static final String FALLBACK = "en";
    public static final List<String> BUNDLED = List.of("en", "ja");
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final Map<String, Map<String, String>> tables;
    private final String language;

    private Messages(Map<String, Map<String, String>> tables, String language) {
        this.tables = tables;
        this.language = language;
    }

    /** @param language {@code auto} (each player's client language), or a language code */
    public static Messages load(String language, Path overrideDir) throws IOException {
        Map<String, Map<String, String>> tables = new HashMap<>();
        for (String lang : BUNDLED) {
            Map<String, String> table = new HashMap<>(bundled(lang));
            Path override = overrideDir.resolve("messages_" + lang + ".properties");
            if (Files.isRegularFile(override)) {
                try (Reader r = Files.newBufferedReader(override, StandardCharsets.UTF_8)) {
                    table.putAll(read(r));
                }
            }
            tables.put(lang, table);
        }
        String lang = language == null ? "auto" : language.trim().toLowerCase(Locale.ROOT);
        return new Messages(tables, lang);
    }

    public static Map<String, String> bundled(String lang) throws IOException {
        String name = lang.equals(FALLBACK) ? "lang/messages.properties" : "lang/messages_" + lang + ".properties";
        try (InputStream in = Messages.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) {
                throw new IOException("missing " + name);
            }
            return read(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static Map<String, String> read(Reader r) throws IOException {
        Properties p = new Properties();
        p.load(r);
        Map<String, String> m = new HashMap<>();
        p.forEach((k, v) -> m.put(k.toString(), v.toString()));
        return m;
    }

    public String languageOf(CommandSender sender) {
        String lang = language;
        if (lang.equals("auto")) {
            lang = sender instanceof Player p ? p.locale().getLanguage() : Locale.getDefault().getLanguage();
        }
        return tables.containsKey(lang) ? lang : FALLBACK;
    }

    public String raw(String lang, String key) {
        String v = tables.getOrDefault(lang, Map.of()).get(key);
        if (v == null) {
            v = tables.get(FALLBACK).get(key);
        }
        return v == null ? key : v;
    }

    public Component get(CommandSender to, String key, Object... args) {
        String lang = languageOf(to);
        return render(to instanceof Player, raw(lang, "chat.run"), raw(lang, "chat.fill"), raw(lang, key), args);
    }

    public void send(CommandSender to, String key, Object... args) {
        to.sendMessage(get(to, key, args));
    }

    static Component render(String template, Object... args) {
        return render(true, "", "", template, args);
    }

    /**
     * Besides MiniMessage's own tags, messages use these, so that all of them look the same:
     * <ul>
     * <li>{@code <ok>}, {@code <warn>}, {@code <no>} and {@code <info>} start a message with a mark: done, look out,
     * not possible, for your information. {@code <row>} indents a line under a heading.
     * <li>{@code <cmd:'/graves'>} is a command that runs when clicked; {@code <suggest:'/graves tp ':'/graves tp 1'>}
     * goes into the chat box, with the second argument as what is shown.
     * <li>{@code <button:'/graves help':'Help'>} and {@code <fill:'/graves tp ':'Teleport'>} do the same as buttons; a
     * third argument is shown when the pointer rests on them.
     * <li>{@code <link:'https://...':'Label'>} is a button that opens a page; the address is shown on it.
     * </ul>
     * The console cannot click and may lack the marks, so it gets coloured text and the commands themselves.
     */
    private static Component render(boolean player, String runHint, String fillHint, String template, Object... args) {
        TagResolver.Builder tags = TagResolver.builder();
        for (int i = 0; i < args.length; i++) {
            String tag = "arg" + i;
            template = template.replace("{" + i + "}", "<" + tag + ">");
            tags.resolver(args[i] instanceof Component c
                    ? Placeholder.component(tag, c)
                    : Placeholder.unparsed(tag, String.valueOf(args[i])));
        }
        mark(tags, player, "ok", "✔ ", NamedTextColor.GREEN);
        mark(tags, player, "warn", "⚠ ", NamedTextColor.YELLOW);
        mark(tags, player, "no", "✖ ", NamedTextColor.RED);
        mark(tags, player, "info", "● ", NamedTextColor.GRAY);
        tags.resolver(TagResolver.resolver("row", Tag.selfClosingInserting(Component.text("  "))));
        command(tags, player, "cmd", true, false, runHint, args);
        command(tags, player, "suggest", false, false, fillHint, args);
        command(tags, player, "button", true, true, runHint, args);
        command(tags, player, "fill", false, true, fillHint, args);
        tags.resolver(TagResolver.resolver("link", (given, ctx) -> {
            String url = fill(given.popOr("link needs an address").value(), args);
            String label = given.hasNext() ? fill(given.pop().value(), args) : url;
            return Tag.selfClosingInserting(player
                    ? Component.text("[" + label + "]", NamedTextColor.AQUA).clickEvent(ClickEvent.openUrl(url))
                            .hoverEvent(HoverEvent.showText(Component.text(url, NamedTextColor.GRAY)))
                    : Component.text(url, NamedTextColor.YELLOW));
        }));
        return MM.deserialize(template, tags.build());
    }

    private static void mark(TagResolver.Builder tags, boolean player, String name, String mark, TextColor color) {
        tags.resolver(TagResolver.resolver(name, player
                ? Tag.inserting(Component.text().color(NamedTextColor.WHITE).append(Component.text(mark, color)).build())
                : Tag.styling(color)));
    }

    private static void command(TagResolver.Builder tags, boolean player, String name, boolean run, boolean button,
                                String hint, Object... args) {
        tags.resolver(TagResolver.resolver(name, (given, ctx) -> {
            String command = fill(given.popOr(name + " needs a command").value(), args);
            String label = given.hasNext() ? fill(given.pop().value(), args) : command.strip();
            String hover = given.hasNext() ? fill(given.pop().value(), args) : hint;
            if (!player) {
                return Tag.selfClosingInserting(Component.text(button ? "(" + command.strip() + ")" : label, NamedTextColor.YELLOW));
            }
            return Tag.selfClosingInserting(Component.text(button ? "[" + label + "]" : label,
                            button ? NamedTextColor.AQUA : NamedTextColor.YELLOW)
                    .clickEvent(run ? ClickEvent.runCommand(command) : ClickEvent.suggestCommand(command))
                    .hoverEvent(HoverEvent.showText(Component.text(hover, NamedTextColor.GRAY))));
        }));
    }

    /** Arguments inside a tag's own arguments, which MiniMessage leaves alone. */
    private static String fill(String s, Object... args) {
        for (int i = 0; i < args.length; i++) {
            s = s.replace("<arg" + i + ">", String.valueOf(args[i]));
        }
        return s;
    }
}
