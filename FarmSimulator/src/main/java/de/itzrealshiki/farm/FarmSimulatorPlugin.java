package de.itzrealshiki.farm;

import de.itzrealshiki.farm.command.FarmCommand;
import de.itzrealshiki.farm.data.FarmerDataStore;
import de.itzrealshiki.farm.gui.FarmGuiManager;
import de.itzrealshiki.farm.items.FarmItemFactory;
import de.itzrealshiki.farm.listener.FarmListener;
import de.itzrealshiki.farm.listener.ProgressionRestrictionListener;
import de.itzrealshiki.farm.manage.DiagnosticLog;
import de.itzrealshiki.farm.manage.ManageManager;
import de.itzrealshiki.farm.npc.StallManager;
import de.itzrealshiki.farm.plot.PlotManager;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.plugin.java.JavaPlugin;

public final class FarmSimulatorPlugin extends JavaPlugin {
    private NamespacedKey itemIdKey;
    private NamespacedKey npcRoleKey;
    private World farmWorld;
    private FarmerDataStore farmerDataStore;
    private FarmItemFactory itemFactory;
    private PlotManager plotManager;
    private FarmGuiManager guiManager;
    private StallManager stallManager;
    private DiagnosticLog diagnosticLog;
    private ManageManager manageManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        diagnosticLog = new DiagnosticLog(this);
        itemIdKey = new NamespacedKey(this, "farm_item");
        npcRoleKey = new NamespacedKey(this, "farm_npc_role");

        try {
            farmerDataStore = new FarmerDataStore(this);
            farmerDataStore.load();
        } catch (RuntimeException exception) {
            getLogger().log(java.util.logging.Level.SEVERE, "Could not load farmer data. Disabling FarmSimulator.", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        String worldName = getConfig().getString("world.name", "farm-world");
        farmWorld = Bukkit.getWorld(worldName);
        if (farmWorld == null) {
            WorldCreator creator = new WorldCreator(worldName);
            creator.environment(World.Environment.NORMAL);
            creator.type(WorldType.FLAT);
            farmWorld = creator.createWorld();
        }

        if (farmWorld == null) {
            getLogger().severe("Could not load or create the farming world '" + worldName + "'.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        farmWorld.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        farmWorld.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        farmWorld.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        farmWorld.setGameRule(GameRule.RANDOM_TICK_SPEED, 3);
        farmWorld.setTime(1000L);
        farmWorld.setStorm(false);
        farmWorld.setThundering(false);
        farmWorld.getWorldBorder().setSize(200_000.0);

        itemFactory = new FarmItemFactory(this);
        plotManager = new PlotManager(this);
        guiManager = new FarmGuiManager(this);
        stallManager = new StallManager(this);
        stallManager.setup(farmWorld);
        manageManager = new ManageManager(this);

        getServer().getPluginManager().registerEvents(new FarmListener(this), this);
        getServer().getPluginManager().registerEvents(new ProgressionRestrictionListener(this), this);
        getServer().getPluginManager().registerEvents(guiManager, this);
        getServer().getPluginManager().registerEvents(manageManager, this);

        FarmCommand farmCommand = new FarmCommand(this);
        if (getCommand("farm") != null) {
            getCommand("farm").setExecutor(farmCommand);
            getCommand("farm").setTabCompleter(farmCommand);
        }
        if (getCommand("manage") != null) {
            getCommand("manage").setExecutor(manageManager);
            getCommand("manage").setTabCompleter(manageManager);
        }

        getLogger().info("FarmSimulator " + getDescription().getVersion()
                + " enabled. Farming world: " + worldName
                + ". Starter fields are 5x5 Dirt; White Seeds grow into Wheat."
                + ". Crafting and manufacturing stations are disabled.");
    }

    @Override
    public void onDisable() {
        if (farmerDataStore != null) farmerDataStore.save();
        if (diagnosticLog != null) diagnosticLog.close();
    }

    public NamespacedKey itemIdKey() { return itemIdKey; }
    public NamespacedKey npcRoleKey() { return npcRoleKey; }
    public World farmWorld() { return farmWorld; }
    public FarmerDataStore farmers() { return farmerDataStore; }
    public FarmItemFactory items() { return itemFactory; }
    public PlotManager plots() { return plotManager; }
    public FarmGuiManager guis() { return guiManager; }
    public StallManager stalls() { return stallManager; }
    public DiagnosticLog diagnostics() { return diagnosticLog; }

    public String currencyName() {
        return getConfig().getString("economy.currency-name", "Coins");
    }

    public int seedPackSize() {
        return Math.max(1, Math.min(64, getConfig().getInt("shop.white-seed-pack-size", 5)));
    }

    public int seedPackPrice() {
        return Math.max(1, getConfig().getInt("shop.white-seed-pack-price", 20));
    }

    public int wheatSellPrice() {
        return Math.max(1, getConfig().getInt("sell.wheat-price", 5));
    }
}
