package sh.aki.boundpack.command;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import sh.aki.boundpack.BoundPackPlugin;
import sh.aki.boundpack.config.PluginConfig;
import sh.aki.boundpack.i18n.Messages;
import sh.aki.boundpack.pack.Packs;
import sh.aki.boundpack.pack.Search;
import sh.aki.boundpack.pack.Shape;
import sh.aki.boundpack.pack.Upgrades;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

public final class BpCommand implements TabExecutor {

    private static final String USE = "boundpack.use";
    private static final String ADMIN = "boundpack.admin";
    private static final int MOST_FOUND = 8;

    private record Kinds(List<String> ids, long at) {
    }

    private final BoundPackPlugin plugin;
    private final Map<Player, Kinds> kinds = new WeakHashMap<>();

    public BpCommand(BoundPackPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages m = plugin.messages();
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.matches("[0-9]{1,2}")) {
            openOwn(sender, Integer.parseInt(sub));
            return true;
        }
        if (!List.of("", "help", "pickup", "upgrade", "sort", "find", "recover").contains(sub) && !sender.hasPermission(ADMIN)) {
            m.send(sender, "error.no-permission");
            return true;
        }
        switch (sub) {
            case "" -> openOwn(sender, 0);
            case "find" -> find(sender, args);
            case "help" -> help(sender);
            case "pickup" -> pickup(sender, args);
            case "upgrade" -> upgrade(sender, args);
            case "sort" -> sort(sender, args);
            case "recover" -> {
                if (!(sender instanceof Player p)) m.send(sender, "error.player-only");
                else if (!p.hasPermission(USE)) m.send(p, "error.no-permission");
                else plugin.packs().recover(p);
            }
            case "give" -> give(sender, args);
            case "open" -> openOther(sender, args);
            case "reload" -> {
                if (!plugin.reload()) {
                    m.send(sender, "reload.failed");
                    return true;
                }
                int warnings = plugin.settings().warnings().size();
                if (warnings == 0) {
                    m.send(sender, "reload.done");
                } else {
                    m.send(sender, "reload.warnings", warnings);
                }
            }
            default -> m.send(sender, "error.unknown", args[0]);
        }
        return true;
    }

    /** @param page from 1, or 0 for {@code /bp} alone */
    private void openOwn(CommandSender sender, int page) {
        Messages m = plugin.messages();
        if (!(sender instanceof Player player)) {
            help(sender);
            return;
        }
        if (!player.hasPermission(USE)) {
            m.send(player, "error.no-permission");
        } else if (!plugin.settings().backpack().openCommand() && !player.hasPermission(ADMIN)) {
            m.send(player, "error.use-item");
        } else {
            int pages = plugin.packs().shapeFor(player).pages();
            if (page > pages) {
                m.send(player, "error.no-page", page, pages);
            } else {
                plugin.packs().openOwn(player, page);
            }
        }
    }

    /** {@code /bp find <name>}: on which page an item is. Without a name: the kind of item in the hand. */
    private void find(CommandSender sender, String[] args) {
        Messages m = plugin.messages();
        if (!(sender instanceof Player player) || !player.hasPermission(USE)) {
            m.send(sender, sender instanceof Player ? "error.no-permission" : "error.player-only");
            return;
        }
        String wanted = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).strip();
        if (wanted.isEmpty()) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) {
                m.send(player, "usage.find");
            } else {
                found(player, Component.translatable(hand.getType()), i -> i.getType() == hand.getType());
            }
            return;
        }
        if (!Search.needsJapanese(wanted) || !plugin.settings().japaneseNames() || plugin.japaneseNames().loaded()) {
            search(player, wanted);
            return;
        }
        // The first search in Japanese since the server started.
        var ready = plugin.japaneseNames().ready();
        if (!ready.isDone()) {
            m.send(player, "find.wait");
        }
        ready.thenAccept(ok -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                if (!ok) {
                    m.send(player, "find.no-names");
                }
                search(player, wanted);
            }
        }));
    }

    /** What to offer after /bp find. Kept for a few seconds: every key typed asks again. */
    private List<String> kinds(Player player) {
        Kinds known = kinds.get(player);
        if (known == null || System.currentTimeMillis() - known.at() > 5000) {
            List<String> ids;
            try {
                ids = plugin.packs().find(player, i -> true).stream().map(f -> f.item().getType().getKey().getKey()).distinct().toList();
            } catch (IllegalStateException e) {
                ids = List.of();
            }
            known = new Kinds(ids, System.currentTimeMillis());
            kinds.put(player, known);
        }
        return known.ids();
    }

    private void search(Player player, String wanted) {
        found(player, Component.text(wanted), i -> {
            String id = i.getType().getKey().getKey();
            return Search.matches(wanted, id, plugin.japaneseNames().of(id), Packs.givenName(i));
        });
    }

    private void found(Player player, Component wanted, Predicate<ItemStack> matches) {
        Messages m = plugin.messages();
        List<Packs.Found> all;
        try {
            all = plugin.packs().find(player, matches);
        } catch (IllegalStateException e) {
            m.send(player, "error.load-failed");
            return;
        }
        if (all.isEmpty()) {
            m.send(player, "find.none", wanted);
            return;
        }
        boolean paged = plugin.packs().shapeFor(player).paged();
        boolean byCommand = plugin.settings().backpack().openCommand() || player.hasPermission(ADMIN);
        m.send(player, "find.header", wanted);
        for (Packs.Found f : all.subList(0, Math.min(all.size(), MOST_FOUND))) {
            Component pages = Component.empty();
            for (int page : paged ? f.pages().keySet() : Set.<Integer>of()) {
                pages = pages.append(Component.space()).append(m.get(player, byCommand ? "find.page" : "find.page-text", page));
            }
            String given = Packs.givenName(f.item());
            m.send(player, "find.line", given.isEmpty() ? Component.translatable(f.item().getType()) : Component.text(given),
                    f.total(), pages);
        }
        if (all.size() > MOST_FOUND) {
            m.send(player, "find.more", all.size() - MOST_FOUND);
        }
    }

    /** {@code /bp upgrade} shows the next step, {@code /bp upgrade confirm} buys it. */
    private void upgrade(CommandSender sender, String[] args) {
        Messages m = plugin.messages();
        if (!(sender instanceof Player player) || !player.hasPermission(USE)) {
            m.send(sender, sender instanceof Player ? "error.no-permission" : "error.player-only");
            return;
        }
        if (!plugin.settings().upgrades().enabled()) {
            m.send(player, "upgrade.disabled");
            return;
        }
        var next = plugin.upgrades().next(player);
        if (next.isEmpty()) {
            m.send(player, "upgrade.maxed");
            return;
        }
        PluginConfig.Step step = next.get();
        Component items = Component.join(JoinConfiguration.commas(true), step.items().entrySet().stream()
                .map(e -> Component.translatable(Upgrades.material(e.getKey())).append(Component.text(" ×" + e.getValue()))).toList());
        if (args.length < 2 || !args[1].equalsIgnoreCase("confirm")) {
            Shape current = plugin.packs().shapeFor(player);
            m.send(player, step.items().isEmpty() ? "upgrade.next-levels" : step.levels() == 0 ? "upgrade.next-items" : "upgrade.next",
                    current.rows(), Shape.of(step.rows(), current.pages()).rows(), step.levels(), items);
            return;
        }
        plugin.packs().close(player);
        switch (plugin.upgrades().buy(player)) {
            case DONE -> m.send(player, "upgrade.done", plugin.packs().shapeFor(player).rows());
            case NOT_ENOUGH_LEVELS -> m.send(player, "upgrade.levels", step.levels());
            case NOT_ENOUGH_ITEMS -> m.send(player, "upgrade.items", items);
            case MAXED -> m.send(player, "upgrade.maxed");
            case DISABLED -> m.send(player, "upgrade.disabled");
        }
    }

    /** {@code /bp sort} sorts now, {@code /bp sort auto [on|off]} each time the backpack is opened. */
    private void sort(CommandSender sender, String[] args) {
        Messages m = plugin.messages();
        if (!(sender instanceof Player player) || !player.hasPermission(USE)) {
            m.send(sender, sender instanceof Player ? "error.no-permission" : "error.player-only");
            return;
        }
        boolean allowed = plugin.settings().autoSort().allowed();
        if (args.length >= 2 && args[1].equalsIgnoreCase("auto")) {
            if (!allowed) {
                m.send(player, "sort.auto-disabled");
                return;
            }
            boolean on = args.length >= 3 ? args[2].equalsIgnoreCase("on") : !plugin.packs().autoSort(player);
            plugin.packs().setAutoSort(player, on);
            m.send(player, on ? "sort.auto-on" : "sort.auto-off");
        } else if (plugin.packs().sort(player)) {
            m.send(player, allowed && !plugin.packs().autoSort(player) ? "sort.done-offer" : "sort.done");
        }
    }

    private void pickup(CommandSender sender, String[] args) {
        Messages m = plugin.messages();
        if (!(sender instanceof Player player)) {
            m.send(sender, "error.player-only");
            return;
        }
        if (!player.hasPermission(USE)) {
            m.send(player, "error.no-permission");
            return;
        }
        if (!plugin.settings().autoPickup().allowed()) {
            m.send(player, "pickup.disabled");
            return;
        }
        boolean on = args.length >= 2 ? args[1].equalsIgnoreCase("on") : !plugin.autoPickup().isOn(player);
        plugin.autoPickup().set(player, on);
        m.send(player, on ? "pickup.on" : "pickup.off");
    }

    private void give(CommandSender sender, String[] args) {
        Messages m = plugin.messages();
        Player target;
        if (args.length >= 2) {
            target = plugin.getServer().getPlayerExact(args[1]);
            if (target == null) {
                m.send(sender, "error.not-online", args[1]);
                return;
            }
        } else if (sender instanceof Player p) {
            target = p;
        } else {
            m.send(sender, "usage.give");
            return;
        }
        if (!plugin.settings().item().enabled()) {
            m.send(sender, "give.disabled");
        } else if (plugin.openers().give(target)) {
            m.send(sender, "give.done", target.getName());
        } else {
            m.send(sender, "give.full", target.getName());
        }
    }

    private void openOther(CommandSender sender, String[] args) {
        Messages m = plugin.messages();
        if (!(sender instanceof Player viewer)) {
            m.send(sender, "error.player-only");
            return;
        }
        if (args.length < 2) {
            m.send(sender, "usage.open");
            return;
        }
        Player owner = plugin.getServer().getPlayerExact(args[1]);
        if (owner == null) {
            m.send(sender, "error.not-online", args[1]);
            return;
        }
        plugin.packs().open(viewer, owner);
    }

    private void help(CommandSender sender) {
        Messages m = plugin.messages();
        m.send(sender, "help.header", plugin.getPluginMeta().getVersion());
        m.send(sender, "help.open");
        m.send(sender, "help.find");
        m.send(sender, "help.sort");
        if (plugin.settings().autoSort().allowed()) {
            m.send(sender, "help.sort-auto");
        }
        if (plugin.settings().autoPickup().allowed()) {
            m.send(sender, "help.pickup");
        }
        if (plugin.settings().upgrades().enabled()) {
            m.send(sender, "help.upgrade");
        }
        if (sender.hasPermission(ADMIN)) {
            List.of("give", "open-other", "reload").forEach(k -> m.send(sender, "help." + k));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        boolean admin = sender.hasPermission(ADMIN);
        if (args.length == 1) {
            options.addAll(List.of("find", "pickup", "sort", "recover", "help"));
            if (plugin.settings().upgrades().enabled()) {
                options.add("upgrade");
            }
            if (admin) {
                options.addAll(List.of("give", "open", "reload"));
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("find")) {
            if (sender instanceof Player p && p.hasPermission(USE)) {
                options.addAll(kinds(p));
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("pickup")) {
            options.addAll(List.of("on", "off"));
        } else if (args[0].equalsIgnoreCase("sort") && plugin.settings().autoSort().allowed()) {
            if (args.length == 2) {
                options.add("auto");
            } else if (args.length == 3 && args[1].equalsIgnoreCase("auto")) {
                options.addAll(List.of("on", "off"));
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("upgrade")) {
            options.add("confirm");
        } else if (admin && args.length == 2
                && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("open"))) {
            plugin.getServer().getOnlinePlayers().forEach(p -> options.add(p.getName()));
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
