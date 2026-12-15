package de.itzrealshiki.raft;

import de.itzrealshiki.raft.command.RaftCommand;
import de.itzrealshiki.raft.data.PlayerProfile;
import de.itzrealshiki.raft.data.ProfileStore;
import de.itzrealshiki.raft.fishing.FishCatalog;
import de.itzrealshiki.raft.game.DriftNetManager;
import de.itzrealshiki.raft.game.OceanWorldGenerator;
import de.itzrealshiki.raft.game.RaftManager;
import de.itzrealshiki.raft.items.RaftItems;
import de.itzrealshiki.raft.listener.RaftListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class RaftSurvivalPlugin extends JavaPlugin {

    private ProfileStore profileStore;
    private RaftItems items;
    private FishCatalog fishCatalog;
    private RaftManager raftManager;
    private DriftNetManager driftNetManager;
    private World oceanWorld;
    private long elapsedSeconds;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.profileStore = new ProfileStore(this);
        this.profileStore.load();
        this.items = new RaftItems(this);
        this.fishCatalog = new FishCatalog(this);
        this.raftManager = new RaftManager(this);
        this.driftNetManager = new DriftNetManager(this);

        int seaLevel = getConfig().getInt("world.sea-level", 62);
        String worldName = getConfig().getString("world.name", "raft-ocean");
        WorldCreator creator = new WorldCreator(worldName);
        creator.environment(World.Environment.NORMAL);
        creator.generator(new OceanWorldGenerator(seaLevel));
        this.oceanWorld = creator.createWorld();

        if (oceanWorld == null) {
            getLogger().severe("The Raft ocean world could not be created. Disabling RaftSurvival.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        oceanWorld.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        oceanWorld.setGameRule(GameRule.DO_INSOMNIA, false);
        oceanWorld.getWorldBorder().setSize(1_000_000.0);
        oceanWorld.setSpawnLocation(0, seaLevel + 2, 0);

        RaftCommand command = new RaftCommand(this);
        if (getCommand("raft") != null) {
            getCommand("raft").setExecutor(command);
            getCommand("raft").setTabCompleter(command);
        }

        getServer().getPluginManager().registerEvents(new RaftListener(this), this);
        Bukkit.getScheduler().runTaskTimer(this, this::tickSurvival, 20L, 20L);

        getLogger().info("RaftSurvival " + getDescription().getVersion() + " enabled. Ocean world: " + worldName);
    }

    @Override
    public void onDisable() {
        if (profileStore != null) {
            profileStore.save();
        }
    }

    private void tickSurvival() {
        elapsedSeconds++;
        driftNetManager.tick(elapsedSeconds);

        boolean thirstEnabled = getConfig().getBoolean("survival.thirst-enabled", true);
        int drainSeconds = Math.max(1, getConfig().getInt("survival.thirst-drain-seconds", 90));
        int damageSeconds = Math.max(1, getConfig().getInt("survival.thirst-damage-seconds", 10));
        int warningThirst = getConfig().getInt("survival.warning-thirst", 20);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().equals(oceanWorld)) {
                continue;
            }

            PlayerProfile profile = profileStore.getOrCreate(player.getUniqueId());

            if (thirstEnabled && elapsedSeconds % drainSeconds == 0) {
                profile.setThirst(Math.max(0, profile.getThirst() - 1));
                profileStore.save();
            }

            if (elapsedSeconds % 10 == 0) {
                NamedTextColor color = profile.getThirst() <= warningThirst
                        ? NamedTextColor.RED : NamedTextColor.AQUA;
                player.sendActionBar(Component.text(
                        "Durst: " + profile.getThirst() + "%  |  Floß-Bausteine: " + profile.getRaftBlocks(),
                        color
                ));
            }

            if (thirstEnabled && profile.getThirst() <= 0 && elapsedSeconds % damageSeconds == 0) {
                player.damage(1.0);
            }
        }
    }

    public ProfileStore profiles() {
        return profileStore;
    }

    public RaftItems items() {
        return items;
    }

    public FishCatalog fish() {
        return fishCatalog;
    }

    public RaftManager rafts() {
        return raftManager;
    }

    public DriftNetManager driftNets() {
        return driftNetManager;
    }

    public World oceanWorld() {
        return oceanWorld;
    }

    public int seaLevel() {
        return getConfig().getInt("world.sea-level", 62);
    }

    public int buildRadius() {
        return getConfig().getInt("raft.build-radius", 24);
    }

    public int thirstFromWater() {
        return getConfig().getInt("survival.thirst-from-water", 35);
    }
}
