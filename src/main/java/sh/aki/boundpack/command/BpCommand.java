package sh.aki.boundpack.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import sh.aki.boundpack.BoundPackPlugin;
import sh.aki.boundpack.i18n.Messages;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BpCommand implements TabExecutor {

    private static final String USE = "boundpack.use";
    private static final String ADMIN = "boundpack.admin";

    private final BoundPackPlugin plugin;

    public BpCommand(BoundPackPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages m = plugin.messages();
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!List.of("", "help", "pickup").contains(sub) && !sender.hasPermission(ADMIN)) {
            m.send(sender, "error.no-permission");
            return true;
        }
        switch (sub) {
            case "" -> openOwn(sender);
            case "help" -> help(sender);
            case "pickup" -> pickup(sender, args);
            case "give" -> give(sender, args);
            case "open" -> openOther(sender, args);
            case "reload" -> {
                plugin.reload();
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

    private void openOwn(CommandSender sender) {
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
            plugin.packs().open(player, player);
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
        if (plugin.settings().autoPickup().allowed()) {
            m.send(sender, "help.pickup");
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
            options.addAll(List.of("pickup", "help"));
            if (admin) {
                options.addAll(List.of("give", "open", "reload"));
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("pickup")) {
            options.addAll(List.of("on", "off"));
        } else if (admin && args.length == 2
                && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("open"))) {
            plugin.getServer().getOnlinePlayers().forEach(p -> options.add(p.getName()));
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
