package sh.aki.boundpack.pack;

import java.text.Normalizer;
import java.util.Locale;

/** Comparing what a player typed with the names of an item. */
public final class Search {

    private Search() {
    }

    /** Whether one of the names has {@code wanted} in it. Ids such as "oak_log" count as "oak log". */
    public static boolean matches(String wanted, String... names) {
        String w = plain(wanted);
        if (w.isEmpty()) {
            return false;
        }
        for (String name : names) {
            if (plain(name).contains(w)) {
                return true;
            }
        }
        return false;
    }

    /** Whether it can only be a Japanese name, or another one that is not in the game's English. */
    public static boolean needsJapanese(String wanted) {
        return wanted.chars().anyMatch(c -> c >= 0x3040);
    }

    /** Upper and lower case, half-width and full-width letters, and hiragana and katakana count as the same. */
    private static String plain(String s) {
        StringBuilder out = new StringBuilder(Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replace('_', ' ').strip());
        for (int i = 0; i < out.length(); i++) {
            char c = out.charAt(i);
            if (c >= 'ぁ' && c <= 'ゖ') {
                out.setCharAt(i, (char) (c - 'ぁ' + 'ァ'));
            }
        }
        return out.toString();
    }
}
