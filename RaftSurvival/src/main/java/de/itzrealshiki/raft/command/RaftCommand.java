package de.itzrealshiki.raft.command;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import de.itzrealshiki.raft.data.PlayerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RaftCommand implements CommandExecutor, TabCompleter {

    private final RaftSurvivalPlugin plugin;

    public RaftCommand(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "start" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("This command can only be used by a player.");
                    return true;
                }

                PlayerProfile profile = plugin.profiles().getOrCreate(player.getUniqueId());
                plugin.rafts().createStarterRaft(profile);
                player.teleport(plugin.rafts().spawnLocation(profile));
                player.sendMessage(Component.text("Willkommen auf deinem Floß! Nutze deine Angel und das Treibgut-Netz, um Ressourcen zu sammeln.", NamedTextColor.AQUA));
                return true;
            }
            case "info" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("This command can only be used by a player.");
                    return true;
                }

                PlayerProfile profile = plugin.profiles().getOrCreate(player.getUniqueId());
                player.sendMessage(Component.text("RaftSurvival – Status", NamedTextColor.GOLD));
                player.sendMessage(Component.text("Durst: " + profile.getThirst() + "%", NamedTextColor.AQUA));
                player.sendMessage(Component.text("Floß-Bausteine: " + profile.getRaftBlocks(), NamedTextColor.GRAY));
                player.sendMessage(Component.text("Fischarten im Grundspiel: " + plugin.fish().all().size(), NamedTextColor.GRAY));
                player.sendMessage(Component.text("Treibgut-Netz: " + (plugin.getConfig().getBoolean("salvage.enabled", true) ? "aktiv" : "deaktiviert"), NamedTextColor.GRAY));
                return true;
            }
            case "give" -> {
                if (!sender.hasPermission("raft.admin")) {
                    sender.sendMessage(Component.text("Dafür fehlt dir die Berechtigung raft.admin.", NamedTextColor.RED));
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Nutze: /raft give <Spieler> <Item-ID> [Anzahl]", NamedTextColor.YELLOW));
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(Component.text("Dieser Spieler ist nicht online.", NamedTextColor.RED));
                    return true;
                }

                int amount = 1;
                if (args.length >= 4) {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
                    } catch (NumberFormatException exception) {
                        sender.sendMessage(Component.text("Die Anzahl muss eine Zahl zwischen 1 und 64 sein.", NamedTextColor.RED));
                        return true;
                    }
                }

                ItemStack stack = plugin.items().createById(args[2], amount);
                if (stack == null) {
                    sender.sendMessage(Component.text("Unbekannte Item-ID. Nutze /raft help.", NamedTextColor.RED));
                    return true;
                }

                target.getInventory().addItem(stack).values().forEach(item ->
                        target.getWorld().dropItemNaturally(target.getLocation(), item));
                sender.sendMessage(Component.text("Item an " + target.getName() + " gegeben.", NamedTextColor.GREEN));
                return true;
            }
            default -> {
                sendHelp(sender);
                return true;
            }
        }
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("RaftSurvival – Befehle", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/raft start – Erstelle dein Start-Floß im Ozean.", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/raft info – Zeigt Durst und Floß-Fortschritt.", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/raft help – Zeigt diese Hilfe.", NamedTextColor.AQUA));
        if (sender.hasPermission("raft.admin")) {
            sender.sendMessage(Component.text("/raft give <Spieler> <Item-ID> [Anzahl] – Gibt Testmaterialien.", NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Item-IDs: raft_plank, fresh_water, driftwood, plastic, scrap, seaweed, drift_net oder Fisch-ID.", NamedTextColor.GRAY));
        }
        if (sender instanceof Player) {
            sender.sendMessage(Component.text("Tipp: Rechtsklick mit dem Treibgut-Netz sammelt schwimmende Ressourcen ein.", NamedTextColor.GRAY));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("start", "info", "help", "give").stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give") && sender.hasPermission("raft.admin")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission("raft.admin")) {
            List<String> ids = new ArrayList<>(List.of("raft_plank", "fresh_water", "driftwood", "plastic", "scrap", "seaweed", "drift_net"));
            plugin.fish().all().stream().map(fish -> fish.id()).forEach(ids::add);
            return ids.stream().filter(value -> value.startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
