package de.itzrealshiki.farm.command;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public final class FarmCommand implements CommandExecutor, TabCompleter {
    private final FarmSimulatorPlugin plugin;

    public FarmCommand(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "plot" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
                plugin.plots().ensurePlot(profile);
                player.teleport(plugin.plots().getPlotSpawn(profile));
                player.sendMessage(Component.text("Teleported to your personal 5x5 farm plot.", NamedTextColor.GREEN));
                return true;
            }
            case "hub", "shop" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                player.teleport(plugin.farmWorld().getSpawnLocation());
                player.sendMessage(Component.text("Welcome to the Farm Hub. Visit the Farmer's Shop or Crop Buyer.", NamedTextColor.GREEN));
                return true;
            }
            case "tutorial", "guide" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                plugin.guis().openTutorial(player);
                return true;
            }
            case "balance", "money" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
                player.sendMessage(Component.text(
                        "Balance: " + profile.getCoins() + " " + plugin.currencyName(),
                        NamedTextColor.GOLD));
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("farm.admin")) {
                    sender.sendMessage(Component.text("You need farm.admin for this command.", NamedTextColor.RED));
                    return true;
                }
                plugin.reloadConfig();
                sender.sendMessage(Component.text("FarmSimulator configuration reloaded.", NamedTextColor.GREEN));
                return true;
            }
            default -> {
                sendHelp(sender);
                return true;
            }
        }
    }

    private boolean playerOnly(CommandSender sender) {
        sender.sendMessage(Component.text("This command can only be used by a player.", NamedTextColor.RED));
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("FarmSimulator", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/farm plot - Teleport to your personal farm.", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/farm hub - Visit the Shop and Sell stalls.", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/farm tutorial - Open the starter guide.", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/farm balance - Check your Coins.", NamedTextColor.GREEN));
        if (sender.hasPermission("farm.admin")) {
            sender.sendMessage(Component.text("/farm reload - Reload FarmSimulator settings.", NamedTextColor.YELLOW));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) return List.of();
        List<String> choices = sender.hasPermission("farm.admin")
                ? List.of("plot", "hub", "tutorial", "balance", "help", "reload")
                : List.of("plot", "hub", "tutorial", "balance", "help");
        return choices.stream()
                .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
                .toList();
    }
}
