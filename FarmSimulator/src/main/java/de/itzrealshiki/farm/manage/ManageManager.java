package de.itzrealshiki.farm.manage;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public final class ManageManager implements CommandExecutor, TabCompleter, Listener {
    private final FarmSimulatorPlugin plugin;

    public ManageManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("farm.admin")) {
            sender.sendMessage(Component.text("You need farm.admin to use server management.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            if (sender instanceof Player player) openHome(player);
            else sendOverview(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "logs", "errors" -> sendLogs(sender);
            case "save" -> saveAll(sender);
            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage(Component.text("FarmSimulator configuration reloaded.", NamedTextColor.GREEN));
            }
            case "worlds" -> sendWorlds(sender);
            case "players" -> sendPlayers(sender);
            case "plugins" -> sendPlugins(sender);
            case "tp" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Only players can teleport.");
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage(Component.text("Usage: /manage tp <world>", NamedTextColor.YELLOW));
                    return true;
                }
                World target = Bukkit.getWorld(args[1]);
                if (target == null) {
                    player.sendMessage(Component.text("That world is not currently loaded.", NamedTextColor.RED));
                    return true;
                }
                player.teleport(target.getSpawnLocation());
                player.sendMessage(Component.text("Teleported to " + target.getName() + ".", NamedTextColor.GREEN));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("FarmSimulator Server Management - /manage", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/manage - Open dashboard", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/manage worlds - List loaded worlds", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/manage players - List online players", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/manage plugins - List installed plugins", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/manage logs - Show recent errors and stack traces", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/manage save - Save farmer data and loaded worlds", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/manage reload - Reload FarmSimulator config", NamedTextColor.GREEN));
        sender.sendMessage(Component.text("/manage tp <world> - Teleport to a loaded world", NamedTextColor.GREEN));
    }

    private void sendOverview(CommandSender sender) {
        sender.sendMessage(Component.text("Server Overview", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("Online players: " + Bukkit.getOnlinePlayers().size()
                + "/" + Bukkit.getMaxPlayers(), NamedTextColor.AQUA));
        sender.sendMessage(Component.text("Loaded worlds: " + Bukkit.getWorlds().size(), NamedTextColor.AQUA));
        sender.sendMessage(Component.text("Installed plugins: " + Bukkit.getPluginManager().getPlugins().length, NamedTextColor.AQUA));
        sender.sendMessage(Component.text("Farm world: " + plugin.farmWorld().getName(), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Farmer data: " + plugin.farmers().getFile(), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Diagnostics: " + plugin.diagnostics().file(), NamedTextColor.GRAY));
    }

    private void sendWorlds(CommandSender sender) {
        sender.sendMessage(Component.text("Loaded Worlds (" + Bukkit.getWorlds().size() + ")", NamedTextColor.GOLD));
        for (World world : Bukkit.getWorlds()) {
            sender.sendMessage(Component.text("- " + world.getName() + " | " + world.getEnvironment()
                    + " | Players: " + world.getPlayers().size()
                    + " | Chunks: " + world.getLoadedChunks().length, NamedTextColor.AQUA));
        }
    }

    private void sendPlayers(CommandSender sender) {
        sender.sendMessage(Component.text("Online Players (" + Bukkit.getOnlinePlayers().size() + ")", NamedTextColor.GOLD));
        for (Player player : Bukkit.getOnlinePlayers()) {
            FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
            sender.sendMessage(Component.text("- " + player.getName()
                    + " | World: " + player.getWorld().getName()
                    + " | Health: " + Math.round(player.getHealth())
                    + " | Coins: " + profile.getCoins(), NamedTextColor.AQUA));
        }
    }

    private void sendPlugins(CommandSender sender) {
        sender.sendMessage(Component.text("Installed Plugins", NamedTextColor.GOLD));
        for (Plugin installed : Bukkit.getPluginManager().getPlugins()) {
            sender.sendMessage(Component.text("- " + installed.getName() + " "
                    + installed.getDescription().getVersion()
                    + (installed.isEnabled() ? " [ENABLED]" : " [DISABLED]"),
                    installed.isEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED));
        }
    }

    private void sendLogs(CommandSender sender) {
        sender.sendMessage(Component.text("FarmSimulator - Recent warnings and errors", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("File: " + plugin.diagnostics().file(), NamedTextColor.GRAY));
        for (String line : plugin.diagnostics().tail(18)) {
            String safe = line.length() > 240 ? line.substring(0, 237) + "..." : line;
            sender.sendMessage(Component.text(safe,
                    line.contains("SEVERE") || line.contains("Exception")
                            ? NamedTextColor.RED : NamedTextColor.YELLOW));
        }
    }

    private void saveAll(CommandSender sender) {
        try {
            plugin.farmers().save();
            for (World world : Bukkit.getWorlds()) world.save();
            sender.sendMessage(Component.text("Farmer data and all loaded worlds were saved.", NamedTextColor.GREEN));
            plugin.diagnostics().info("Administrator " + sender.getName() + " saved farmer data and loaded worlds.");
        } catch (RuntimeException exception) {
            plugin.diagnostics().error("Could not save server data from /manage.", exception);
            sender.sendMessage(Component.text("Saving failed. Check /manage logs.", NamedTextColor.RED));
        }
    }

    public void openHome(Player player) {
        MenuHolder holder = new MenuHolder("home");
        Inventory inventory = create(holder, 27, "FarmSimulator Management");

        button(holder, 10, Material.BEACON, "Server Overview", List.of(
                "Online: " + Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers(),
                "Worlds: " + Bukkit.getWorlds().size(),
                "Plugins: " + Bukkit.getPluginManager().getPlugins().length
        ), this::showOverview);
        button(holder, 12, Material.MAP, "Worlds", List.of("Inspect loaded worlds and player counts"), this::openWorlds);
        button(holder, 14, Material.PLAYER_HEAD, "Players", List.of("Inspect online players and their Coins"), this::openPlayers);
        button(holder, 16, Material.BOOKSHELF, "Plugins", List.of("Inspect installed plugins and versions"), this::openPlugins);
        button(holder, 20, Material.REDSTONE, "Error Logs", List.of("Plugin diagnostics and Paper errors"), this::openLogs);
        button(holder, 22, Material.CHEST, "Save All", List.of("Save farmer data and loaded worlds"), this::saveAll);
        button(holder, 24, Material.WRITABLE_BOOK, "Reload Config", List.of("Reload only FarmSimulator config.yml"), p -> {
            plugin.reloadConfig();
            p.sendMessage(Component.text("FarmSimulator configuration reloaded.", NamedTextColor.GREEN));
            openHome(p);
        });

        player.openInventory(inventory);
    }

    private void showOverview(Player player) {
        sendOverview(player);
    }

    private void openWorlds(Player player) {
        MenuHolder holder = new MenuHolder("worlds");
        Inventory inventory = create(holder, 54, "Manage - Worlds");
        List<World> worlds = new ArrayList<>(Bukkit.getWorlds());
        worlds.sort(Comparator.comparing(World::getName, String.CASE_INSENSITIVE_ORDER));
        for (int i = 0; i < Math.min(36, worlds.size()); i++) {
            World world = worlds.get(i);
            button(holder, i, Material.MAP, world.getName(), List.of(
                    "Environment: " + world.getEnvironment(),
                    "Players: " + world.getPlayers().size(),
                    "Loaded chunks: " + world.getLoadedChunks().length,
                    "Spawn: " + world.getSpawnLocation().getBlockX() + ", "
                            + world.getSpawnLocation().getBlockY() + ", " + world.getSpawnLocation().getBlockZ(),
                    "Click to teleport to this world."
            ), p -> {
                p.teleport(world.getSpawnLocation());
                p.sendMessage(Component.text("Teleported to " + world.getName() + ".", NamedTextColor.GREEN));
            });
        }
        addFooter(holder);
        player.openInventory(inventory);
    }

    private void openPlayers(Player player) {
        MenuHolder holder = new MenuHolder("players");
        Inventory inventory = create(holder, 54, "Manage - Players");
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        for (int i = 0; i < Math.min(36, players.size()); i++) {
            Player target = players.get(i);
            FarmerProfile profile = plugin.farmers().getOrCreate(target.getUniqueId());
            button(holder, i, Material.PLAYER_HEAD, target.getName(), List.of(
                    "World: " + target.getWorld().getName(),
                    "Health: " + Math.round(target.getHealth()),
                    "Minecraft hunger: " + target.getFoodLevel(),
                    "Farm Coins: " + profile.getCoins(),
                    "UUID: " + target.getUniqueId()
            ), p -> p.sendMessage(Component.text(target.getName()
                    + " | " + target.getWorld().getName()
                    + " | " + profile.getCoins() + " Coins", NamedTextColor.AQUA)));
        }
        addFooter(holder);
        player.openInventory(inventory);
    }

    private void openPlugins(Player player) {
        MenuHolder holder = new MenuHolder("plugins");
        Inventory inventory = create(holder, 54, "Manage - Plugins");
        Plugin[] installed = Bukkit.getPluginManager().getPlugins();
        for (int i = 0; i < Math.min(36, installed.length); i++) {
            Plugin current = installed[i];
            Material icon = current.isEnabled()
                    ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
            button(holder, i, icon, current.getName(), List.of(
                    "Version: " + current.getDescription().getVersion(),
                    "Status: " + (current.isEnabled() ? "Enabled" : "Disabled"),
                    "Main class: " + current.getDescription().getMain()
            ), p -> p.sendMessage(Component.text(current.getName() + " "
                    + current.getDescription().getVersion()
                    + (current.isEnabled() ? " [ENABLED]" : " [DISABLED]"),
                    current.isEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED)));
        }
        addFooter(holder);
        player.openInventory(inventory);
    }

    private void openLogs(Player player) {
        MenuHolder holder = new MenuHolder("logs");
        Inventory inventory = create(holder, 54, "Manage - Error Logs");
        List<String> lines = plugin.diagnostics().tail(36);
        for (int i = 0; i < Math.min(36, lines.size()); i++) {
            String line = lines.get(i);
            String compact = line.replace('\n', ' ').replace('\r', ' ');
            String title = compact.length() > 45 ? compact.substring(0, 42) + "..." : compact;
            button(holder, i, line.contains("SEVERE") || line.contains("Exception")
                            ? Material.REDSTONE_BLOCK : Material.PAPER,
                    title, List.of("Click to print the full line to chat."),
                    p -> p.sendMessage(Component.text(line,
                            line.contains("SEVERE") || line.contains("Exception")
                                    ? NamedTextColor.RED : NamedTextColor.YELLOW)));
        }
        button(holder, 45, Material.BOOK, "Diagnostics File", List.of(plugin.diagnostics().file().toString()),
                p -> p.sendMessage(Component.text("Diagnostics: " + plugin.diagnostics().file(), NamedTextColor.AQUA)));
        addFooter(holder);
        player.openInventory(inventory);
    }

    private void addFooter(MenuHolder holder) {
        button(holder, 49, Material.ARROW, "Back", List.of("Return to management dashboard"), this::openHome);
        button(holder, 53, Material.SUNFLOWER, "Refresh", List.of("Refresh this page"), p -> {
            switch (holder.page) {
                case "worlds" -> openWorlds(p);
                case "players" -> openPlayers(p);
                case "plugins" -> openPlugins(p);
                case "logs" -> openLogs(p);
                default -> openHome(p);
            }
        });
    }

    private Inventory create(MenuHolder holder, int size, String title) {
        Inventory inventory = Bukkit.createInventory(holder, size, Component.text(title));
        holder.inventory = inventory;
        return inventory;
    }

    private void button(MenuHolder holder, int slot, Material material, String name,
                        List<String> loreText, Consumer<Player> action) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        for (String line : loreText) {
            lore.add(Component.text(line, NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        holder.inventory.setItem(slot, stack);
        holder.actions.put(slot, action);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        Consumer<Player> action = holder.actions.get(event.getRawSlot());
        if (action == null) return;
        try {
            action.accept(player);
        } catch (RuntimeException exception) {
            plugin.diagnostics().error("Manage dashboard action failed on page " + holder.page, exception);
            player.sendMessage(Component.text("That action failed. Check /manage logs.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("farm.admin")) return List.of();
        if (args.length == 1) return List.of("logs", "save", "reload", "worlds", "players", "plugins", "tp");
        if (args.length == 2 && args[0].equalsIgnoreCase("tp")) {
            return Bukkit.getWorlds().stream().map(World::getName).toList();
        }
        return List.of();
    }

    private static final class MenuHolder implements InventoryHolder {
        private final String page;
        private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
        private Inventory inventory;

        private MenuHolder(String page) {
            this.page = page;
        }

        @Override public Inventory getInventory() {
            return inventory;
        }
    }
}
