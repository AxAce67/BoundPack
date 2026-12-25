package sh.aki.boundpack;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import sh.aki.boundpack.bstats.Metrics;
import sh.aki.boundpack.command.BpCommand;
import sh.aki.boundpack.config.PluginConfig;
import sh.aki.boundpack.i18n.Messages;
import sh.aki.boundpack.item.JapaneseNames;
import sh.aki.boundpack.item.Openers;
import sh.aki.boundpack.pack.AutoPickup;
import sh.aki.boundpack.pack.PackStore;
import sh.aki.boundpack.pack.Packs;
import sh.aki.boundpack.pack.Upgrades;

import java.io.File;
import java.io.IOException;
import java.util.Objects;

public final class BoundPackPlugin extends JavaPlugin {

    private volatile PluginConfig settings;
    private volatile Messages messages;
    private Packs packs;
    private Openers openers;
    private AutoPickup autoPickup;
    private Upgrades upgrades;
    private JapaneseNames japaneseNames;

    @Override
    public void onEnable() {
        if (!load()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        upgrades = new Upgrades(this);
        japaneseNames = new JapaneseNames(getDataFolder().toPath(), getServer().getMinecraftVersion(), getLogger());
        packs = new Packs(this, new PackStore(new NamespacedKey(this, "contents")));
        openers = new Openers(this);
        autoPickup = new AutoPickup(this);
        openers.reload();
        getServer().getPluginManager().registerEvents(packs, this);
        getServer().getPluginManager().registerEvents(openers, this);
        getServer().getPluginManager().registerEvents(autoPickup, this);

        BpCommand command = new BpCommand(this);
        PluginCommand bp = Objects.requireNonNull(getCommand("bp"));
        bp.setExecutor(command);
        bp.setTabCompleter(command);
        getServer().getPluginManager().registerEvents(new Updates(this), this);
        new Metrics(this, 36198);
    }

    @Override
    public void onDisable() {
        // Plugins are disabled before players are saved on shutdown, so this still reaches the player data.
        if (packs != null) {
            packs.closeAll();
        }
        if (openers != null) {
            openers.unregisterRecipe();
        }
    }

    /** Reloads config and messages. On failure the previous state is kept. */
    public boolean load() {
        try {
            saveDefaultConfig();
            if (settings != null) {
                // reloadConfig would take a file with a mistake in it for an empty one.
                new YamlConfiguration().load(new File(getDataFolder(), "config.yml"));
            }
            reloadConfig();
            PluginConfig parsed = PluginConfig.parse(getConfig(), BoundPackPlugin::isItem);
            Messages loaded = Messages.load(parsed.language(), getDataFolder().toPath().resolve("lang"));
            parsed.warnings().forEach(w -> getLogger().warning("config.yml: " + w));
            settings = parsed;
            messages = loaded;
            return true;
        } catch (InvalidConfigurationException e) {
            getLogger().warning("Not reloaded, config.yml has a mistake: " + e.getMessage());
            return false;
        } catch (IOException | RuntimeException e) {
            getLogger().severe("Could not load the configuration: " + e);
            return false;
        }
    }

    public JapaneseNames japaneseNames() {
        return japaneseNames;
    }

    /** False if the settings could not be read; the ones before stay. */
    public boolean reload() {
        packs.closeAll();
        boolean ok = load();
        openers.reload();
        return ok;
    }

    public static boolean isItem(String name) {
        Material m = Material.matchMaterial(name);
        return m != null && m.isItem() && !m.isAir();
    }

    public PluginConfig settings() {
        return settings;
    }

    public Messages messages() {
        return messages;
    }

    public Packs packs() {
        return packs;
    }

    public Openers openers() {
        return openers;
    }

    public AutoPickup autoPickup() {
        return autoPickup;
    }

    public Upgrades upgrades() {
        return upgrades;
    }
}
