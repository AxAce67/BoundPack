package sh.aki.boundpack.item;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The game's Japanese item names, for searching. A server doesn't have them, so they are fetched from Mojang the first
 * time somebody searches in Japanese, once per Minecraft version (about 1 MB), and kept.
 */
public final class JapaneseNames {

    private static final String MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String OBJECTS = "https://resources.download.minecraft.net/";
    private static final String JAPANESE = "minecraft/lang/ja_jp.json";
    private static final long RETRY_MILLIS = 600_000;

    private final Path file;
    private final String version;
    private final Logger log;
    /** Item id ("oak_log") to name; empty until loaded. */
    private volatile Map<String, String> names = Map.of();
    private CompletableFuture<Boolean> loading;
    private volatile long failedAt;

    public JapaneseNames(Path folder, String version, Logger log) {
        this.file = folder.resolve("item-names-ja-" + version + ".json");
        this.version = version;
        this.log = log;
    }

    public boolean loaded() {
        return !names.isEmpty();
    }

    /** Gets the names ready. False when they could not be fetched; that is tried again after some minutes. */
    public synchronized CompletableFuture<Boolean> ready() {
        boolean again = loading != null && loading.isDone() && !loaded() && System.currentTimeMillis() - failedAt > RETRY_MILLIS;
        if (loading == null || again) {
            CompletableFuture<Boolean> result = new CompletableFuture<>();
            loading = result;
            Thread t = new Thread(() -> result.complete(load()), "BoundPack item names");
            t.setDaemon(true);
            t.start();
        }
        return loading;
    }

    private boolean load() {
        try {
            if (!Files.isRegularFile(file)) {
                log.info("Downloading the Japanese item names from Mojang (once)...");
                Map<String, String> picked = pick(JsonParser.parseString(fetch(version)).getAsJsonObject());
                Files.createDirectories(file.getParent());
                Path part = file.resolveSibling(file.getFileName() + ".part");
                Files.writeString(part, new Gson().toJson(picked));
                Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
            }
            use(JsonParser.parseString(Files.readString(file)).getAsJsonObject());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) {
            log.log(Level.WARNING, "Could not get the Japanese item names, so /bp find only knows the English ones."
                    + " Tried again when somebody searches in ten minutes or later", e);
        }
        if (!loaded()) {
            failedAt = System.currentTimeMillis();
        }
        return loaded();
    }

    void use(JsonObject byId) {
        Map<String, String> out = new TreeMap<>();
        byId.entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
        names = out;
    }

    /** Item and block names out of the game's whole language file; an item's own name wins over its block's. */
    static Map<String, String> pick(JsonObject all) {
        Map<String, String> out = new TreeMap<>();
        for (String kind : List.of("block.minecraft.", "item.minecraft.")) {
            for (var e : all.entrySet()) {
                if (e.getKey().startsWith(kind) && e.getKey().indexOf('.', kind.length()) < 0) {
                    out.put(e.getKey().substring(kind.length()), e.getValue().getAsString());
                }
            }
        }
        return out;
    }

    /** The name of an item id such as "oak_log", or "" when it is not known. */
    public String of(String id) {
        return names.getOrDefault(id, "");
    }

    // --- Fetching -------------------------------------------------------------------------------------------

    private static String fetch(String version) throws IOException, InterruptedException {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
        for (JsonElement v : json(get(http, MANIFEST, null)).getAsJsonArray("versions")) {
            JsonObject o = v.getAsJsonObject();
            if (o.get("id").getAsString().equals(version)) {
                JsonObject index = json(get(http, o.get("url").getAsString(), o.get("sha1").getAsString()))
                        .getAsJsonObject("assetIndex");
                JsonObject found = json(get(http, index.get("url").getAsString(), index.get("sha1").getAsString()))
                        .getAsJsonObject("objects").getAsJsonObject(JAPANESE);
                if (found == null) {
                    throw new IOException("Mojang does not list " + JAPANESE);
                }
                String hash = found.get("hash").getAsString();
                return get(http, OBJECTS + hash.substring(0, 2) + "/" + hash, hash);
            }
        }
        throw new IOException("Mojang does not list version " + version);
    }

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    /** A text file, refused unless it matches Mojang's checksum (when there is one). */
    private static String get(HttpClient http, String url, String sha1) throws IOException, InterruptedException {
        HttpResponse<byte[]> r = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (r.statusCode() != 200) {
            throw new IOException(url + ": HTTP " + r.statusCode());
        }
        try {
            if (sha1 != null && !HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(r.body()))
                    .equalsIgnoreCase(sha1)) {
                throw new IOException(url + " does not match Mojang's checksum");
            }
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        return new String(r.body(), StandardCharsets.UTF_8);
    }
}
