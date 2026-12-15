package de.itzrealshiki.raft.manage;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import de.itzrealshiki.raft.data.PlayerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.function.Consumer;

public final class ManageManager implements CommandExecutor, TabCompleter, Listener {
    private final RaftSurvivalPlugin plugin;

    public ManageManager(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("raft.admin")) {
            sender.sendMessage(Component.text("Dafür brauchst du die Berechtigung raft.admin.", NamedTextColor.RED));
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
                sender.sendMessage(Component.text("RaftSurvival-Konfiguration neu geladen.", NamedTextColor.GREEN));
            }
            case "worlds" -> sendWorlds(sender);
            case "players" -> sendPlayers(sender);
            case "plugins" -> sendPlugins(sender);
            case "barrel" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Nutze: /manage barrel <Spieler>", NamedTextColor.YELLOW));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(Component.text("Der Spieler muss online sein, damit sein Startfass geprüft werden kann.", NamedTextColor.RED));
                    return true;
                }
                PlayerProfile profile = plugin.raftProfile(target);
                plugin.rafts().createStarterRaft(profile);
                boolean repaired = plugin.rafts().repairStarterBarrel(profile, true);
                sender.sendMessage(Component.text(repaired
                        ? "Startfass von " + target.getName() + " wurde geprüft und mit Startmaterial befüllt."
                        : "Startfass konnte nicht repariert werden. Prüfe /manage logs.",
                        repaired ? NamedTextColor.GREEN : NamedTextColor.RED));
            }
            case "tp" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Dieser Befehl kann nur von Spielern genutzt werden.");
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage(Component.text("Nutze: /manage tp <Weltname>", NamedTextColor.YELLOW));
                    return true;
                }
                World targetWorld = Bukkit.getWorld(args[1]);
                if (targetWorld == null) {
                    player.sendMessage(Component.text("Diese Welt ist nicht geladen.", NamedTextColor.RED));
                    return true;
                }
                player.teleport(targetWorld.getSpawnLocation());
                player.sendMessage(Component.text("Teleportiert nach " + targetWorld.getName() + ".", NamedTextColor.GREEN));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("Serververwaltung – /manage", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/manage – Dashboard öffnen", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/manage worlds – Geladene Welten anzeigen", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/manage players – Online-Spieler anzeigen", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/manage plugins – Installierte Plugins anzeigen", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/manage logs – RaftSurvival-Warnungen und Fehler", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/manage save – Welten und Spielerdaten speichern", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/manage reload – RaftSurvival-Konfiguration neu laden", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/manage barrel <Spieler> – Startfass reparieren", NamedTextColor.AQUA));
        sender.sendMessage(Component.text("/manage tp <Weltname> – In eine geladene Welt reisen", NamedTextColor.AQUA));
    }

    private void sendOverview(CommandSender sender) {
        sender.sendMessage(Component.text("Serverübersicht", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("Online-Spieler: " + Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers(), NamedTextColor.AQUA));
        sender.sendMessage(Component.text("Geladene Welten: " + Bukkit.getWorlds().size(), NamedTextColor.AQUA));
        sender.sendMessage(Component.text("Installierte Plugins: " + Bukkit.getPluginManager().getPlugins().length, NamedTextColor.AQUA));
        sender.sendMessage(Component.text("RaftSurvival: " + plugin.getDescription().getVersion(), NamedTextColor.GRAY));
        sender.sendMessage(Component.text("Diagnose: " + plugin.diagnostics().file(), NamedTextColor.GRAY));
    }

    private void sendWorlds(CommandSender sender) {
        sender.sendMessage(Component.text("Geladene Welten (" + Bukkit.getWorlds().size() + ")", NamedTextColor.GOLD));
        for (World world : Bukkit.getWorlds()) {
            sender.sendMessage(Component.text("- " + world.getName() + " | " + world.getEnvironment()
                    + " | Spieler: " + world.getPlayers().size()
                    + " | Chunks: " + world.getLoadedChunks().length, NamedTextColor.AQUA));
        }
    }

    private void sendPlayers(CommandSender sender) {
        sender.sendMessage(Component.text("Online-Spieler (" + Bukkit.getOnlinePlayers().size() + ")", NamedTextColor.GOLD));
        for (Player player : Bukkit.getOnlinePlayers()) {
            sender.sendMessage(Component.text("- " + player.getName() + " | " + player.getWorld().getName()
                    + " | HP: " + Math.round(player.getHealth()) + " | Hunger: " + player.getFoodLevel()
                    + " | " + player.getGameMode(), NamedTextColor.AQUA));
        }
    }

    private void sendPlugins(CommandSender sender) {
        sender.sendMessage(Component.text("Installierte Plugins", NamedTextColor.GOLD));
        for (Plugin installed : Bukkit.getPluginManager().getPlugins()) {
            sender.sendMessage(Component.text("- " + installed.getName() + " "
                    + installed.getDescription().getVersion()
                    + (installed.isEnabled() ? " [AN]" : " [AUS]"),
                    installed.isEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED));
        }
    }

    private void sendLogs(CommandSender sender) {
        List<String> lines = plugin.diagnostics().tail(18);
        sender.sendMessage(Component.text("RaftSurvival – letzte Warnungen und Fehler", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("Datei: " + plugin.diagnostics().file(), NamedTextColor.GRAY));
        for (String line : lines) {
            String safe = line.length() > 240 ? line.substring(0, 237) + "..." : line;
            sender.sendMessage(Component.text(safe, line.contains("SEVERE") ? NamedTextColor.RED : NamedTextColor.YELLOW));
        }
    }

    private void saveAll(CommandSender sender) {
        try {
            plugin.profiles().save();
            plugin.teams().save();
            for (World world : Bukkit.getWorlds()) world.save();
            sender.sendMessage(Component.text("Spielerprofile, Teams und alle geladenen Welten wurden gespeichert.", NamedTextColor.GREEN));
            plugin.diagnostics().info("Administrator " + sender.getName() + " saved profiles, teams and loaded worlds.");
        } catch (RuntimeException exception) {
            plugin.diagnostics().error("Could not save server data from /manage.", exception);
            sender.sendMessage(Component.text("Speichern fehlgeschlagen. Prüfe /manage logs.", NamedTextColor.RED));
        }
    }

    public void openHome(Player player) {
        MenuHolder holder = new MenuHolder("home");
        Inventory inventory = Bukkit.createInventory(holder, 27, Component.text("Serververwaltung"));
        holder.inventory = inventory;

        button(holder, 10, Material.BEACON, "Serverübersicht", List.of(
                "Online: " + Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers(),
                "Welten: " + Bukkit.getWorlds().size(),
                "Plugins: " + Bukkit.getPluginManager().getPlugins().length
        ), p -> { sendOverview(p); });
        button(holder, 12, Material.GRASS_BLOCK, "Welten", List.of("Alle geladenen Serverwelten ansehen"), this::openWorlds);
        button(holder, 14, Material.PLAYER_HEAD, "Spieler", List.of("Online-Spieler und Details ansehen"), this::openPlayers);
        button(holder, 16, Material.BOOKSHELF, "Plugins", List.of("Installierte Plugins und Versionen ansehen"), this::openPlugins);
        button(holder, 20, Material.COMPARATOR, "Raft-Steuerung", List.of("Hunger, Durst und Treibgut ein-/ausschalten"), this::openControls);
        button(holder, 22, Material.REDSTONE, "Fehlerprotokoll", List.of("RaftSurvival-Warnungen, Fehler und Stacktraces"), this::openLogs);
        button(holder, 24, Material.CHEST, "Alles speichern", List.of("Profile, Teams und alle geladenen Welten"), this::saveAll);
        player.openInventory(inventory);
    }

    private void openWorlds(Player player) {
        MenuHolder holder = new MenuHolder("worlds");
        Inventory inventory = Bukkit.createInventory(holder, 54, Component.text("Manage – Welten"));
        holder.inventory = inventory;
        List<World> worlds = new ArrayList<>(Bukkit.getWorlds());
        worlds.sort(Comparator.comparing(World::getName, String.CASE_INSENSITIVE_ORDER));
        for (int i = 0; i < Math.min(36, worlds.size()); i++) {
            World world = worlds.get(i);
            button(holder, i, Material.MAP, world.getName(), List.of(
                    "Typ: " + world.getEnvironment(),
                    "Spieler: " + world.getPlayers().size(),
                    "Geladene Chunks: " + world.getLoadedChunks().length,
                    "Spawn: " + world.getSpawnLocation().getBlockX() + ", "
                            + world.getSpawnLocation().getBlockY() + ", " + world.getSpawnLocation().getBlockZ(),
                    "Klicken für Details in Chat"
            ), p -> p.sendMessage(Component.text(world.getName() + " | " + world.getWorldFolder()
                    + " | " + world.getEnvironment() + " | Spieler " + world.getPlayers().size(),
                    NamedTextColor.AQUA)));
        }
        footer(holder);
        player.openInventory(inventory);
    }

    private void openPlayers(Player player) {
        MenuHolder holder = new MenuHolder("players");
        Inventory inventory = Bukkit.createInventory(holder, 54, Component.text("Manage – Spieler"));
        holder.inventory = inventory;
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        for (int i = 0; i < Math.min(36, players.size()); i++) {
            Player target = players.get(i);
            PlayerProfile profile = plugin.profiles().getOrCreate(target.getUniqueId());
            button(holder, i, Material.PLAYER_HEAD, target.getName(), List.of(
                    "Welt: " + target.getWorld().getName(),
                    "Lebenspunkte: " + Math.round(target.getHealth()),
                    "Minecraft-Hunger: " + target.getFoodLevel(),
                    "Raft-Durst: " + profile.getThirst() + "%",
                    "Raft-Hunger: " + profile.getHunger(),
                    "UUID: " + target.getUniqueId()
            ), p -> p.sendMessage(Component.text(target.getName() + " | Welt " + target.getWorld().getName()
                    + " | HP " + Math.round(target.getHealth()) + " | Raft-Durst " + profile.getThirst()
                    + "% | Raft-Hunger " + profile.getHunger() + "%", NamedTextColor.AQUA)));
        }
        footer(holder);
        player.openInventory(inventory);
    }

    private void openPlugins(Player player) {
        MenuHolder holder = new MenuHolder("plugins");
        Inventory inventory = Bukkit.createInventory(holder, 54, Component.text("Manage – Plugins"));
        holder.inventory = inventory;
        Plugin[] installed = Bukkit.getPluginManager().getPlugins();
        for (int i = 0; i < Math.min(36, installed.length); i++) {
            Plugin current = installed[i];
            Material material = current.isEnabled() ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
            button(holder, i, material, current.getName(), List.of(
                    "Version: " + current.getDescription().getVersion(),
                    "Status: " + (current.isEnabled() ? "Aktiv" : "Deaktiviert"),
                    "Hauptklasse: " + current.getDescription().getMain()
            ), p -> p.sendMessage(Component.text(current.getName() + " " + current.getDescription().getVersion()
                    + " | " + (current.isEnabled() ? "Aktiv" : "Deaktiviert"), NamedTextColor.AQUA)));
        }
        button(holder, 45, Material.REPEATER, "Konfiguration neu laden", List.of("Lädt plugins/RaftSurvival/config.yml neu"), p -> {
            plugin.reloadConfig();
            p.sendMessage(Component.text("RaftSurvival-Konfiguration neu geladen.", NamedTextColor.GREEN));
            openPlugins(p);
        });
        footer(holder);
        player.openInventory(inventory);
    }

    private void openControls(Player player) {
        MenuHolder holder = new MenuHolder("controls");
        Inventory inventory = Bukkit.createInventory(holder, 27, Component.text("Manage – Raft-Steuerung"));
        holder.inventory = inventory;
        button(holder, 10, Material.POTION, "Durstsystem: " + state("survival.thirst-enabled"), List.of("Klicken zum Umschalten"), p -> {
            toggle("survival.thirst-enabled");
            openControls(p);
        });
        button(holder, 12, Material.COOKED_COD, "Hungersystem: " + state("survival.hunger-enabled"), List.of("Klicken zum Umschalten"), p -> {
            toggle("survival.hunger-enabled");
            openControls(p);
        });
        button(holder, 14, Material.FISHING_ROD, "Treibgut: " + state("salvage.enabled"), List.of("Klicken zum Umschalten"), p -> {
            toggle("salvage.enabled");
            openControls(p);
        });
        button(holder, 16, Material.CHEST, "Startfass reparieren", List.of("Nutze /manage barrel <Spieler>"), p ->
                p.sendMessage(Component.text("Nutze /manage barrel " + p.getName() + " oder wähle einen Spieler über den Befehl.", NamedTextColor.YELLOW)));
        button(holder, 22, Material.WRITABLE_BOOK, "Fehlerprotokoll", List.of("Zeigt gespeicherte Warnungen und Fehler"), this::openLogs);
        footer(holder);
        player.openInventory(inventory);
    }

    private String state(String path) {
        return plugin.getConfig().getBoolean(path, true) ? "AN" : "AUS";
    }

    private void toggle(String path) {
        boolean next = !plugin.getConfig().getBoolean(path, true);
        plugin.getConfig().set(path, next);
        plugin.saveConfig();
        plugin.diagnostics().info(path + " changed to " + next + " in /manage.");
    }

    private void openLogs(Player player) {
        MenuHolder holder = new MenuHolder("logs");
        Inventory inventory = Bukkit.createInventory(holder, 54, Component.text("Manage – Fehlerprotokoll"));
        holder.inventory = inventory;
        List<String> lines = plugin.diagnostics().tail(36);
        for (int i = 0; i < Math.min(36, lines.size()); i++) {
            String line = lines.get(i);
            String compact = line.replace('\n', ' ').replace('\r', ' ');
            String title = compact.length() > 48 ? compact.substring(0, 45) + "..." : compact;
            button(holder, i, line.contains("SEVERE") ? Material.REDSTONE_BLOCK : Material.PAPER,
                    title, List.of("Klicken, um den Eintrag im Chat zu lesen."),
                    p -> p.sendMessage(Component.text(line, line.contains("SEVERE") ? NamedTextColor.RED : NamedTextColor.YELLOW)));
        }
        button(holder, 45, Material.BOOK, "Logdatei öffnen", List.of(plugin.diagnostics().file().toString()),
                p -> p.sendMessage(Component.text("Diagnose-Datei: " + plugin.diagnostics().file(), NamedTextColor.AQUA)));
        footer(holder);
        player.openInventory(inventory);
    }

    private void footer(MenuHolder holder) {
        button(holder, 49, Material.ARROW, "Zurück", List.of("Hauptmenü"), this::openHome);
        button(holder, 53, Material.SUNFLOWER, "Aktualisieren", List.of("Ansicht neu laden"), p -> {
            switch (holder.page) {
                case "worlds" -> openWorlds(p);
                case "players" -> openPlayers(p);
                case "plugins" -> openPlugins(p);
                case "logs" -> openLogs(p);
                case "controls" -> openControls(p);
                default -> openHome(p);
            }
        });
    }

    private void button(MenuHolder holder, int slot, Material material, String name,
                        List<String> loreText, Consumer<Player> action) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        for (String line : loreText) {
            lore.add(Component.text(line, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        holder.inventory.setItem(slot, item);
        holder.actions.put(slot, action);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        Consumer<Player> action = holder.actions.get(event.getRawSlot());
        if (action != null) {
            try {
                action.accept(player);
            } catch (RuntimeException exception) {
                plugin.diagnostics().error("Manage dashboard action failed on page " + holder.page, exception);
                player.sendMessage(Component.text("Aktion fehlgeschlagen. Prüfe /manage logs.", NamedTextColor.RED));
            }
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
        if (!sender.hasPermission("raft.admin")) return List.of();
        if (args.length == 1) return List.of("logs", "save", "reload", "worlds", "players", "plugins", "barrel", "tp");
        if (args.length == 2 && args[0].equalsIgnoreCase("barrel")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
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
