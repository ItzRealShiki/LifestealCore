package de.itzrealshiki.raft;

import de.itzrealshiki.raft.command.RaftCommand;
import de.itzrealshiki.raft.data.PlayerProfile;
import de.itzrealshiki.raft.data.ProfileStore;
import de.itzrealshiki.raft.fishing.FishCatalog;
import de.itzrealshiki.raft.game.CraftingManager;
import de.itzrealshiki.raft.game.DriftNetManager;
import de.itzrealshiki.raft.game.GrillManager;
import de.itzrealshiki.raft.game.OceanWorldGenerator;
import de.itzrealshiki.raft.game.RaftManager;
import de.itzrealshiki.raft.game.RaftTeamManager;
import de.itzrealshiki.raft.game.WaterPurifierManager;
import de.itzrealshiki.raft.items.RaftItems;
import de.itzrealshiki.raft.listener.RaftListener;
import de.itzrealshiki.raft.manage.DiagnosticLog;
import de.itzrealshiki.raft.manage.ManageManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Properties;

public final class RaftSurvivalPlugin extends JavaPlugin {
    private ProfileStore profileStore;
    private RaftTeamManager teamManager;
    private RaftItems items;
    private FishCatalog fishCatalog;
    private RaftManager raftManager;
    private DriftNetManager driftNetManager;
    private CraftingManager craftingManager;
    private WaterPurifierManager waterPurifierManager;
    private GrillManager grillManager;
    private DiagnosticLog diagnosticLog;
    private ManageManager manageManager;
    private World oceanWorld;
    private long elapsedSeconds;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        diagnosticLog = new DiagnosticLog(this);

        if (!prepareOneTimeReset()) {
            getLogger().severe("RaftSurvival has been disabled until the one-time all-world reset is completed offline.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        int seaLevel = getConfig().getInt("world.sea-level", 62);
        String worldName = getConfig().getString("world.name", "raft-ocean");
        if (isReservedServerWorld(worldName)) {
            getLogger().severe("The configured RaftSurvival world name '" + worldName
                    + "' matches the server's main world, Nether or End. Choose a separate world.name.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (Bukkit.getWorld(worldName) != null) {
            getLogger().severe("The configured RaftSurvival world '" + worldName
                    + "' is already loaded by the server or another plugin. Choose a unique world.name.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        profileStore = new ProfileStore(this);
        profileStore.load();
        teamManager = new RaftTeamManager(this);
        teamManager.load();
        items = new RaftItems(this);
        fishCatalog = new FishCatalog(this);
        raftManager = new RaftManager(this);
        driftNetManager = new DriftNetManager(this);
        craftingManager = new CraftingManager(this);
        waterPurifierManager = new WaterPurifierManager(this);
        grillManager = new GrillManager(this);
        manageManager = new ManageManager(this);

        WorldCreator creator = new WorldCreator(worldName);
        creator.environment(World.Environment.NORMAL);
        creator.generator(new OceanWorldGenerator(seaLevel));
        oceanWorld = creator.createWorld();

        if (oceanWorld == null) {
            getLogger().severe("The Raft ocean world could not be created. Disabling RaftSurvival.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        oceanWorld.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        oceanWorld.setGameRule(GameRule.DO_INSOMNIA, false);
        oceanWorld.getWorldBorder().setSize(1_000_000.0);
        oceanWorld.setSpawnLocation(0, seaLevel + 2, 0);

        RaftCommand raftCommand = new RaftCommand(this);
        if (getCommand("raft") != null) {
            getCommand("raft").setExecutor(raftCommand);
            getCommand("raft").setTabCompleter(raftCommand);
        }
        if (getCommand("manage") != null) {
            getCommand("manage").setExecutor(manageManager);
            getCommand("manage").setTabCompleter(manageManager);
        }

        getServer().getPluginManager().registerEvents(new RaftListener(this), this);
        getServer().getPluginManager().registerEvents(manageManager, this);
        Bukkit.getScheduler().runTaskTimer(this, this::tickSurvival, 20L, 20L);
        diagnosticLog.info("RaftSurvival " + getDescription().getVersion()
                + " enabled. Ocean world: " + worldName
                + ". Management dashboard: /manage");
    }

    private boolean isReservedServerWorld(String candidate) {
        File propertiesFile = new File(Bukkit.getWorldContainer(), "server.properties");
        Properties properties = new Properties();
        if (propertiesFile.isFile()) {
            try (FileInputStream input = new FileInputStream(propertiesFile)) {
                properties.load(input);
            } catch (IOException exception) {
                getLogger().log(java.util.logging.Level.WARNING,
                        "Could not read server.properties while validating world.name.", exception);
            }
        }
        String levelName = properties.getProperty("level-name", "world").trim();
        List<String> protectedNames = List.of(levelName, levelName + "_nether", levelName + "_the_end");
        return protectedNames.stream().anyMatch(name -> name.equalsIgnoreCase(candidate));
    }

    private boolean prepareOneTimeReset() {
        File marker = new File(getDataFolder(), "all-worlds-reset-0.4.0.done");
        try {
            saveBundledResource("reset-all-worlds-once.bat");
            saveBundledResource("reset-all-worlds-once.ps1");
        } catch (IllegalArgumentException exception) {
            getLogger().log(java.util.logging.Level.SEVERE, "Could not install the one-time reset helper scripts.", exception);
            return false;
        }

        if (marker.isFile()) {
            diagnosticLog.info("One-time all-world reset marker found; no further world folders will be deleted.");
            return true;
        }

        getLogger().severe("ONE-TIME RESET REQUIRED: stop the server and run "
                + new File(getDataFolder(), "reset-all-worlds-once.bat")
                + ". It removes every recognized Minecraft world folder once, then the server recreates its default worlds.");
        getLogger().severe("RaftSurvival will remain disabled until all-worlds-reset-0.4.0.done exists.");
        return false;
    }

    private void saveBundledResource(String resourceName) {
        File target = new File(getDataFolder(), resourceName);
        if (!target.isFile()) {
            saveResource(resourceName, false);
        }
    }

    @Override
    public void onDisable() {
        if (profileStore != null) profileStore.save();
        if (teamManager != null) teamManager.save();
        if (diagnosticLog != null) diagnosticLog.close();
    }

    private void tickSurvival() {
        elapsedSeconds++;
        driftNetManager.tick(elapsedSeconds);

        boolean thirstEnabled = getConfig().getBoolean("survival.thirst-enabled", true);
        boolean hungerEnabled = getConfig().getBoolean("survival.hunger-enabled", true);
        int thirstDrain = Math.max(1, getConfig().getInt("survival.thirst-drain-seconds", 90));
        int hungerDrain = Math.max(1, getConfig().getInt("survival.hunger-drain-seconds", 110));
        int damageSeconds = Math.max(1, getConfig().getInt("survival.thirst-damage-seconds", 10));
        int warning = getConfig().getInt("survival.warning-thirst", 20);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().equals(oceanWorld)) continue;
            PlayerProfile profile = profileStore.getOrCreate(player.getUniqueId());

            if (thirstEnabled && elapsedSeconds % thirstDrain == 0) {
                profile.setThirst(profile.getThirst() - 1);
                profileStore.save();
            }
            if (hungerEnabled && elapsedSeconds % hungerDrain == 0) {
                profile.setHunger(profile.getHunger() - 1);
                profileStore.save();
            }

            if (elapsedSeconds % 10 == 0) {
                PlayerProfile raft = raftProfile(player);
                NamedTextColor thirstColor = profile.getThirst() <= warning ? NamedTextColor.RED : NamedTextColor.AQUA;
                NamedTextColor hungerColor = profile.getHunger() <= 20 ? NamedTextColor.RED : NamedTextColor.GOLD;
                player.sendActionBar(Component.text(
                        "Durst: " + profile.getThirst() + "%", thirstColor)
                        .append(Component.text("  |  Hunger: " + profile.getHunger() + "%", hungerColor))
                        .append(Component.text("  |  Floß: " + raft.getRaftBlocks(), NamedTextColor.GRAY)));
            }

            if ((thirstEnabled && profile.getThirst() <= 0 || hungerEnabled && profile.getHunger() <= 0)
                    && elapsedSeconds % damageSeconds == 0) {
                player.damage(1.0);
            }
        }
    }

    public ProfileStore profiles() { return profileStore; }
    public RaftTeamManager teams() { return teamManager; }
    public PlayerProfile raftProfile(Player player) {
        return profileStore.getOrCreate(teamManager.ownerOf(player.getUniqueId()));
    }
    public RaftItems items() { return items; }
    public FishCatalog fish() { return fishCatalog; }
    public RaftManager rafts() { return raftManager; }
    public DriftNetManager driftNets() { return driftNetManager; }
    public CraftingManager crafting() { return craftingManager; }
    public WaterPurifierManager purifier() { return waterPurifierManager; }
    public GrillManager grill() { return grillManager; }
    public DiagnosticLog diagnostics() { return diagnosticLog; }
    public ManageManager manage() { return manageManager; }
    public World oceanWorld() { return oceanWorld; }
    public int seaLevel() { return getConfig().getInt("world.sea-level", 62); }
    public int buildRadius() { return getConfig().getInt("raft.build-radius", 24); }
    public int thirstFromWater() { return getConfig().getInt("survival.thirst-from-water", 35); }
}
