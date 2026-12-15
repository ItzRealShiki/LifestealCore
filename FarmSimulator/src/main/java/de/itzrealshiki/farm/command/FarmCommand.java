package de.itzrealshiki.farm.command;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import org.bukkit.World;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import java.util.ArrayList;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
                World world = plugin.farmWorlds().getOrCreate(profile);
                plugin.plots().ensurePlot(profile, world);
                plugin.stalls().setup(world, player.getUniqueId());
                player.teleport(plugin.plots().getPlotSpawn(profile, world));
                player.sendMessage(Component.text("Your farm.", NamedTextColor.GREEN));
                return true;
            }
            case "hub", "shop" -> {
                if (!(sender instanceof Player player)) return playerOnly(sender);
                FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
                World world = plugin.farmWorlds().getOrCreate(profile);
                plugin.plots().ensurePlot(profile, world);
                plugin.stalls().setup(world, player.getUniqueId());
                player.teleport(world.getSpawnLocation());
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
                        profile.getCoins() + " " + plugin.currencyName(),
                        NamedTextColor.GOLD));
                return true;
            }
            case "give" -> {
                return giveItems(sender, args);
            }
            case "reload" -> {
                if (!sender.hasPermission("farm.admin")) {
                    sender.sendMessage(Component.text("You need farm.admin for this command.", NamedTextColor.RED));
                    return true;
                }
                plugin.reloadConfig();
                sender.sendMessage(Component.text("FarmSimulator config reloaded.", NamedTextColor.GREEN));
                return true;
            }
            default -> {
                sendHelp(sender);
                return true;
            }
        }
    }


    private boolean giveItems(CommandSender sender, String[] args) {
        if (!sender.hasPermission("farm.admin")) {
            sender.sendMessage(Component.text("You need farm.admin for this command.", NamedTextColor.RED));
            return true;
        }
        if (args.length < 2 || args.length > 4) {
            sendGiveUsage(sender);
            return true;
        }
        String itemName = args[1];
        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Integer.parseInt(args[2]);
            } catch (NumberFormatException exception) {
                sender.sendMessage(Component.text("Amount must be a number.", NamedTextColor.RED));
                return true;
            }
        }
        if (amount < 1 || amount > 2304) {
            sender.sendMessage(Component.text("Amount must be between 1 and 2304.", NamedTextColor.RED));
            return true;
        }
        Player target = sender instanceof Player player ? player : null;
        if (args.length == 4) {
            target = Bukkit.getPlayerExact(args[3]);
            if (target == null) {
                sender.sendMessage(Component.text("That player is not online.", NamedTextColor.RED));
                return true;
            }
        }
        if (target == null) {
            sender.sendMessage(Component.text("Please specify an online player when using the console.", NamedTextColor.RED));
            sendGiveUsage(sender);
            return true;
        }

        ItemStack template = createGiveItem(itemName);
        if (template == null) {
            sender.sendMessage(Component.text("Unknown or non-item material: " + itemName, NamedTextColor.RED));
            sender.sendMessage(Component.text("Custom items: white_seeds, wooden_hoe. Bukkit item materials are also supported.", NamedTextColor.GRAY));
            return true;
        }
        Player recipient = target;
        int remaining = amount;
        while (remaining > 0) {
            int stackAmount = Math.min(remaining, template.getMaxStackSize());
            ItemStack stack = template.clone();
            stack.setAmount(stackAmount);
            recipient.getInventory().addItem(stack).values().forEach(leftover ->
                    recipient.getWorld().dropItemNaturally(recipient.getLocation(), leftover));
            remaining -= stackAmount;
        }
        recipient.sendMessage(Component.text("You received " + amount + "x " + displayItemName(itemName) + ".", NamedTextColor.GREEN));
        if (!(sender instanceof Player source) || !source.getUniqueId().equals(recipient.getUniqueId())) {
            sender.sendMessage(Component.text("Gave " + amount + "x " + displayItemName(itemName)
                    + " to " + recipient.getName() + ".", NamedTextColor.GREEN));
        }
        return true;
    }

    private ItemStack createGiveItem(String input) {
        String key = input.toLowerCase(Locale.ROOT).replace('-', '_');
        return switch (key) {
            case "white_seeds", "white_seed", "seeds", "starter_seeds" -> plugin.items().createWhiteSeeds(1);
            case "wooden_hoe", "starter_hoe", "hoe" -> plugin.items().createStarterHoe();
            default -> {
                Material material = Material.matchMaterial(input);
                if (material == null) material = Material.matchMaterial(input.toUpperCase(Locale.ROOT));
                if (material == null || material.isAir() || !material.isItem()) yield null;
                yield new ItemStack(material);
            }
        };
    }

    private String displayItemName(String itemName) {
        return switch (itemName.toLowerCase(Locale.ROOT).replace('-', '_')) {
            case "white_seeds", "white_seed", "seeds", "starter_seeds" -> "White Seeds";
            case "wooden_hoe", "starter_hoe", "hoe" -> "Wooden Hoe";
            default -> itemName.toUpperCase(Locale.ROOT);
        };
    }

    private void sendGiveUsage(CommandSender sender) {
        sender.sendMessage(Component.text("Usage: /farm give <item> [amount] [player]", NamedTextColor.YELLOW));
    }

    private boolean playerOnly(CommandSender sender) {
        sender.sendMessage(Component.text("This command can only be used by a player.", NamedTextColor.RED));
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("FarmSimulator", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/farm plot - Your farm.", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/farm hub - Your shop and sell stalls.", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/farm tutorial - Open the farm guide.", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/farm balance - Check your Coins.", NamedTextColor.GREEN));
        if (sender.hasPermission("farm.admin")) {
            sender.sendMessage(Component.text("/farm reload - Reload settings.", NamedTextColor.YELLOW));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> choices = new ArrayList<>(List.of("plot", "hub", "tutorial", "balance", "help"));
            if (sender.hasPermission("farm.admin")) {
                choices.add("give");
                choices.add("reload");
            }
            return filter(choices, args[0]);
        }
        if (!sender.hasPermission("farm.admin") || !args[0].equalsIgnoreCase("give")) return List.of();
        if (args.length == 2) {
            List<String> choices = new ArrayList<>(List.of("white_seeds", "wooden_hoe", "wheat"));
            Bukkit.getOnlinePlayers().stream().map(Player::getName).forEach(choices::add);
            return filter(choices, args[1]);
        }
        if (args.length == 3) return filter(List.of("1", "5", "16", "32", "64"), args[2]);
        if (args.length == 4) return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[3]);
        return List.of();
    }

    private List<String> filter(List<String> values, String input) {
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(input.toLowerCase(Locale.ROOT)))
                .toList();
    }
}
