package sh.aki.boundpack.i18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessagesTest {

    private static final Pattern ARG = Pattern.compile("\\{(\\d)}");

    @Test
    void bundlesHaveTheSameKeysAndArguments() throws IOException {
        Map<String, String> en = Messages.bundled("en");
        for (String lang : Messages.BUNDLED) {
            Map<String, String> other = Messages.bundled(lang);
            assertEquals(new TreeSet<>(en.keySet()), new TreeSet<>(other.keySet()), lang);
            for (String key : en.keySet()) {
                assertEquals(args(en.get(key)), args(other.get(key)), lang + " " + key);
            }
        }
    }

    @Test
    void everyKeyUsedInCodeExists() throws IOException {
        Map<String, String> en = Messages.bundled("en");
        Pattern literal = Pattern.compile("\"((?:error|chat|give|pickup|sort|upgrade|page|find|reload|usage|help)\\.[a-z.-]+)\"");
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            // config paths look like message keys, so the config code and the main class are skipped
            for (Path f : files.filter(p -> p.toString().endsWith(".java") && !p.toString().contains("/config/")
                    && !p.endsWith("BoundPackPlugin.java")).toList()) {
                Matcher m = literal.matcher(Files.readString(f));
                while (m.find()) {
                    String key = m.group(1);
                    if (!key.endsWith(".")) {
                        assertTrue(en.containsKey(key), f.getFileName() + ": " + key);
                    }
                }
            }
        }
    }

    @Test
    void argumentsCannotInjectTags() {
        Component c = Messages.render("<red>Hi {0}", "<green>evil");
        assertEquals("Hi <green>evil", PlainTextComponentSerializer.plainText().serialize(c));
    }

    @Test
    void componentArgumentsKeepTheirStyle() {
        Component c = Messages.render("<gray>to {0}", Component.text("Lobby", NamedTextColor.GREEN));
        assertEquals("to Lobby", PlainTextComponentSerializer.plainText().serialize(c));
        assertTrue(c.toString().contains("green"));
    }

    /** The console shows a command it cannot click, and no marks that its font may lack. */
    @Test
    void buttonsCarryTheirCommand() {
        Component c = Messages.render("<ok>Done {0} <button:'/x go {0}':'Go'>", 3);
        assertEquals("✔ Done 3 [Go]", PlainTextComponentSerializer.plainText().serialize(c));
        assertTrue(c.toString().contains("/x go 3"), c.toString());
        Component typed = Messages.render("<suggest:'/x open ':'/x open <player>'> <gray>{0}", "it");
        assertEquals("/x open <player> it", PlainTextComponentSerializer.plainText().serialize(typed));
    }

    @Test
    void everyMessageParses() throws IOException {
        for (String lang : Messages.BUNDLED) {
            for (Map.Entry<String, String> e : Messages.bundled(lang).entrySet()) {
                String text = PlainTextComponentSerializer.plainText()
                        .serialize(Messages.render(e.getValue(), 0, 1, 2, 3, 4, 5, 6, 7, 8));
                assertTrue(!text.matches("(?s).*(<(?!player|number|item|プレイヤー|番号|アイテム)|[{}]).*"), lang + " " + e.getKey() + ": " + text);
            }
        }
    }

    private static TreeSet<String> args(String template) {
        TreeSet<String> s = new TreeSet<>();
        Matcher m = ARG.matcher(template);
        while (m.find()) {
            s.add(m.group(1));
        }
        return s;
    }
}
