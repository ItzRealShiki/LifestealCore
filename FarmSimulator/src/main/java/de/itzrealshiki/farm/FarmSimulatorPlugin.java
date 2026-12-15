package de.itzrealshiki.farm;

import de.itzrealshiki.farm.command.FarmCommand;
import de.itzrealshiki.farm.data.FarmerDataStore;
import de.itzrealshiki.farm.growth.FarmCropGrowthManager;
import de.itzrealshiki.farm.gui.FarmGuiManager;
import de.itzrealshiki.farm.items.FarmItemFactory;
import de.itzrealshiki.farm.listener.FarmListener;
import de.itzrealshiki.farm.listener.ProgressionRestrictionListener;
import de.itzrealshiki.farm.manage.DiagnosticLog;
import de.itzrealshiki.farm.manage.ManageManager;
import de.itzrealshiki.farm.npc.StallManager;
import de.itzrealshiki.farm.plot.PlotManager;
import de.itzrealshiki.farm.world.FarmWorldManager;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class FarmSimulatorPlugin extends JavaPlugin {
    private NamespacedKey itemIdKey;
    private NamespacedKey npcRoleKey;
    private NamespacedKey npcOwnerKey;
    private FarmerDataStore farmerDataStore;
    private FarmItemFactory itemFactory;
    private PlotManager plotManager;
    private FarmWorldManager farmWorldManager;
    private FarmCropGrowthManager cropGrowthManager;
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
        npcOwnerKey = new NamespacedKey(this, "farm_npc_owner");

        try {
            farmerDataStore = new FarmerDataStore(this);
            farmerDataStore.load();
        } catch (RuntimeException exception) {
            getLogger().log(java.util.logging.Level.SEVERE, "Could not load farmer data. Disabling FarmSimulator.", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        itemFactory = new FarmItemFactory(this);
        plotManager = new PlotManager(this);
        farmWorldManager = new FarmWorldManager(this);
        cropGrowthManager = new FarmCropGrowthManager(this);
        cropGrowthManager.load();
        guiManager = new FarmGuiManager(this);
        stallManager = new StallManager(this);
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
        }

        getLogger().info("FarmSimulator " + getDescription().getVersion()
                + " enabled. Each player has a private farm with custom crop growth times.");
    }

    @Override
    public void onDisable() {
        if (cropGrowthManager != null) cropGrowthManager.close();
        if (farmerDataStore != null) farmerDataStore.save();
        if (diagnosticLog != null) diagnosticLog.close();
    }

    public NamespacedKey itemIdKey() { return itemIdKey; }
    public NamespacedKey npcRoleKey() { return npcRoleKey; }
    public NamespacedKey npcOwnerKey() { return npcOwnerKey; }
    public FarmerDataStore farmers() { return farmerDataStore; }
    public FarmItemFactory items() { return itemFactory; }
    public PlotManager plots() { return plotManager; }
    public FarmWorldManager farmWorlds() { return farmWorldManager; }
    public FarmCropGrowthManager cropGrowth() { return cropGrowthManager; }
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
        return Math.max(1, getConfig().getInt("sell.crops.WHEAT", 5));
    }
}
