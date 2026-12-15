package de.itzrealshiki.farm.manage;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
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
import java.util.Map;
import java.util.function.Consumer;

public final class ManageManager implements CommandExecutor, Listener {
    private final FarmSimulatorPlugin plugin;

    public ManageManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("farm.admin")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Use /manage in-game.", NamedTextColor.YELLOW));
            return true;
        }

        // /manage is intentionally the only management command.
        openHome(player);
        return true;
    }

    public void openHome(Player player) {
        MenuHolder holder = new MenuHolder("home");
        Inventory inventory = create(holder, 27, "Farm Management");

        button(holder, 10, Material.BEACON, "Overview", List.of(), this::openOverview);
        button(holder, 12, Material.MAP, "Worlds", List.of(), this::openWorlds);
        button(holder, 14, Material.PLAYER_HEAD, "Players", List.of(), this::openPlayers);
        button(holder, 16, Material.BOOKSHELF, "Plugins", List.of(), this::openPlugins);
        button(holder, 20, Material.REDSTONE, "Logs", List.of(), this::openLogs);
        button(holder, 22, Material.CHEST, "Save All", List.of(), this::saveAll);
        button(holder, 24, Material.WRITABLE_BOOK, "Reload Config", List.of(), p -> {
            plugin.reloadConfig();
            p.sendActionBar(Component.text("Config reloaded.", NamedTextColor.GREEN));
            openHome(p);
        });

        player.openInventory(inventory);
    }

    private void openOverview(Player player) {
        MenuHolder holder = new MenuHolder("overview");
        Inventory inventory = create(holder, 27, "Server Overview");
        button(holder, 11, Material.PLAYER_HEAD,
                "Players: " + Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers(),
                List.of(), p -> openPlayers(p));
        button(holder, 13, Material.MAP, "Loaded Worlds: " + Bukkit.getWorlds().size(),
                List.of(), p -> openWorlds(p));
        button(holder, 15, Material.BOOKSHELF,
                "Plugins: " + Bukkit.getPluginManager().getPlugins().length,
                List.of(), p -> openPlugins(p));
        button(holder, 22, Material.ARROW, "Back", List.of(), this::openHome);
        player.openInventory(inventory);
    }

    private void openWorlds(Player player) {
        MenuHolder holder = new MenuHolder("worlds");
        Inventory inventory = create(holder, 54, "Loaded Worlds");
        List<World> worlds = new ArrayList<>(Bukkit.getWorlds());
        worlds.sort(Comparator.comparing(World::getName, String.CASE_INSENSITIVE_ORDER));

        for (int i = 0; i < Math.min(36, worlds.size()); i++) {
            World world = worlds.get(i);
            button(holder, i, Material.MAP, world.getName(), List.of(
                    world.getEnvironment().name(),
                    "Players: " + world.getPlayers().size(),
                    "Chunks: " + world.getLoadedChunks().length
            ), p -> {
                p.teleport(world.getSpawnLocation());
                p.closeInventory();
            });
        }
        addFooter(holder);
        player.openInventory(inventory);
    }

    private void openPlayers(Player player) {
        MenuHolder holder = new MenuHolder("players");
        Inventory inventory = create(holder, 54, "Online Players");
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));

        for (int i = 0; i < Math.min(36, players.size()); i++) {
            Player target = players.get(i);
            FarmerProfile profile = plugin.farmers().getOrCreate(target.getUniqueId());
            button(holder, i, Material.PLAYER_HEAD, target.getName(), List.of(
                    "World: " + target.getWorld().getName(),
                    "Coins: " + profile.getCoins()
            ), p -> openPlayerDetails(p, target));
        }
        addFooter(holder);
        player.openInventory(inventory);
    }

    private void openPlayerDetails(Player viewer, Player target) {
        MenuHolder holder = new MenuHolder("player_details");
        Inventory inventory = create(holder, 27, target.getName());
        FarmerProfile profile = plugin.farmers().getOrCreate(target.getUniqueId());
        button(holder, 11, Material.PLAYER_HEAD, target.getName(), List.of(), p -> { });
        button(holder, 13, Material.MAP, target.getWorld().getName(), List.of(), p -> {
            p.teleport(target.getLocation());
            p.closeInventory();
        });
        button(holder, 15, Material.GOLD_INGOT, profile.getCoins() + " Coins", List.of(), p -> { });
        button(holder, 22, Material.ARROW, "Back", List.of(), this::openPlayers);
        viewer.openInventory(inventory);
    }

    private void openPlugins(Player player) {
        MenuHolder holder = new MenuHolder("plugins");
        Inventory inventory = create(holder, 54, "Installed Plugins");
        Plugin[] installed = Bukkit.getPluginManager().getPlugins();

        for (int i = 0; i < Math.min(36, installed.length); i++) {
            Plugin current = installed[i];
            Material icon = current.isEnabled()
                    ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
            button(holder, i, icon, current.getName(), List.of(
                    current.getDescription().getVersion(),
                    current.isEnabled() ? "Enabled" : "Disabled"
            ), p -> { });
        }
        addFooter(holder);
        player.openInventory(inventory);
    }

    private void openLogs(Player player) {
        MenuHolder holder = new MenuHolder("logs");
        Inventory inventory = create(holder, 54, "Server Logs");
        List<String> lines = plugin.diagnostics().tail(36);

        for (int i = 0; i < Math.min(36, lines.size()); i++) {
            String line = lines.get(i);
            String compact = line.replace('\n', ' ').replace('\r', ' ');
            String title = compact.length() > 45 ? compact.substring(0, 42) + "..." : compact;
            Material icon = line.contains("SEVERE") || line.contains("Exception")
                    ? Material.REDSTONE_BLOCK : Material.PAPER;
            button(holder, i, icon, title, List.of(),
                    p -> sendCopyPrompt(p, line));
        }

        button(holder, 45, Material.WRITABLE_BOOK, "Copy Logs", List.of(),
                p -> sendCopyPrompt(p, String.join("\n", plugin.diagnostics().tail(200))));
        addFooter(holder);
        player.openInventory(inventory);
    }

    private void sendCopyPrompt(Player player, String content) {
        Component prompt = Component.text("Logs: ", NamedTextColor.GRAY)
                .append(Component.text("[Click to copy]", NamedTextColor.GREEN)
                        .clickEvent(ClickEvent.copyToClipboard(content)));
        player.sendMessage(prompt);
    }

    private void saveAll(Player player) {
        try {
            plugin.farmers().save();
            for (World world : Bukkit.getWorlds()) world.save();
            plugin.diagnostics().info("Administrator " + player.getName() + " saved farmer data and loaded worlds.");
            player.sendActionBar(Component.text("Saved.", NamedTextColor.GREEN));
            openHome(player);
        } catch (RuntimeException exception) {
            plugin.diagnostics().error("Could not save server data from the management GUI.", exception);
            player.sendActionBar(Component.text("Save failed.", NamedTextColor.RED));
            openLogs(player);
        }
    }

    private void addFooter(MenuHolder holder) {
        button(holder, 49, Material.ARROW, "Back", List.of(), this::openHome);
        button(holder, 53, Material.SUNFLOWER, "Refresh", List.of(), p -> {
            switch (holder.page) {
                case "overview" -> openOverview(p);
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
        if (lore.isEmpty()) meta.lore(null);
        else meta.lore(lore);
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
            plugin.diagnostics().error("Manage GUI action failed on page " + holder.page, exception);
            player.sendActionBar(Component.text("Action failed.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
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
