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
                if (!(sender instanceof Player player)) return playerOnly(sender);
                PlayerProfile raft = plugin.raftProfile(player);
                plugin.rafts().createStarterRaft(raft);
                player.teleport(plugin.rafts().spawnLocation(raft));
                player.sendMessage(Component.text("Willkommen auf deinem Floß! Sammle Treibgut, angle Fische und erweitere eure Plattform.", NamedTextColor.AQUA));
                return true;
            }
            case "info" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                PlayerProfile personal = plugin.profiles().getOrCreate(player.getUniqueId());
                PlayerProfile raft = plugin.raftProfile(player);
                player.sendMessage(Component.text("RaftSurvival – Status", NamedTextColor.GOLD));
                player.sendMessage(Component.text("Durst: " + personal.getThirst() + "%  |  Hunger: " + personal.getHunger() + "%", NamedTextColor.AQUA));
                player.sendMessage(Component.text("Floß-Bauteile: " + raft.getRaftBlocks(), NamedTextColor.GRAY));
                player.sendMessage(Component.text("Fischarten: " + plugin.fish().all().size(), NamedTextColor.GRAY));
                plugin.teams().sendInfo(player);
                return true;
            }
            case "craft" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                if (!player.getWorld().equals(plugin.oceanWorld())) {
                    player.sendMessage(Component.text("Die Floß-Werkbank kannst du nur in der Ozeanwelt öffnen.", NamedTextColor.RED));
                    return true;
                }
                plugin.crafting().open(player);
                return true;
            }
            case "invite" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                if (args.length < 2) {
                    player.sendMessage(Component.text("Nutze: /raft invite <Spieler>", NamedTextColor.YELLOW));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    player.sendMessage(Component.text("Dieser Spieler ist nicht online.", NamedTextColor.RED));
                    return true;
                }
                plugin.teams().invite(player, target);
                return true;
            }
            case "accept" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                plugin.teams().accept(player, args.length >= 2 ? args[1] : null);
                return true;
            }
            case "leave" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                plugin.teams().leave(player);
                PlayerProfile ownRaft = plugin.profiles().getOrCreate(player.getUniqueId());
                plugin.rafts().createStarterRaft(ownRaft);
                player.teleport(plugin.rafts().spawnLocation(ownRaft));
                return true;
            }
            case "team" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                plugin.teams().sendInfo(player);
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

    private boolean playerOnly(CommandSender sender) {
        sender.sendMessage(Component.text("Dieser Befehl kann nur von Spielern genutzt werden.", NamedTextColor.RED));
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("RaftSurvival – Befehle", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/raft start – Erstelle dein Floß oder reise zu deinem Team.", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/raft info – Zeigt Durst, Hunger und Floß-Team.", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/raft craft – Öffnet die Floß-Werkbank.", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/raft invite <Spieler> – Lädt jemanden auf dein Floß ein.", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/raft accept [Besitzer-ID] – Nimmt eine Team-Einladung an.", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/raft team – Zeigt dein Team.", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/raft leave – Verlässt dein Team.", NamedTextColor.AQUA));
        if (sender.hasPermission("raft.admin")) {
            sender.sendMessage(Component.text("/raft give <Spieler> <Item-ID> [Anzahl] – Gibt Testmaterialien.", NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("IDs: raft_plank, raft_rail, raft_storage, water_purifier, grill, raft_lantern, fresh_water, salt_water, cooked_fish, driftwood, plastic, scrap, seaweed, drift_net oder Fisch-ID.", NamedTextColor.GRAY));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("start", "info", "craft", "invite", "accept", "team", "leave", "help", "give")
                    .stream().filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("invite")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(value -> value.startsWith(args[1])).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give") && sender.hasPermission("raft.admin")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission("raft.admin")) {
            List<String> ids = new ArrayList<>(List.of("raft_plank", "raft_rail", "raft_storage", "water_purifier",
                    "grill", "raft_lantern", "fresh_water", "salt_water", "cooked_fish", "drift_net",
                    "driftwood", "plastic", "scrap", "seaweed"));
            plugin.fish().all().stream().map(fish -> fish.id()).forEach(ids::add);
            return ids.stream().filter(value -> value.startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
