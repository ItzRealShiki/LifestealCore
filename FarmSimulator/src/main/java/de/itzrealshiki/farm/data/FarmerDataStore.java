package de.itzrealshiki.farm.data;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class FarmerDataStore {
    private final FarmSimulatorPlugin plugin;
    private final File file;
    private final Map<UUID, FarmerProfile> profiles = new HashMap<>();
    private YamlConfiguration data;
    private int nextPlotId;

    public FarmerDataStore(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "farmers.yml");
    }

    public void load() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            throw new IllegalStateException("Could not create FarmSimulator data folder.");
        }
        data = YamlConfiguration.loadConfiguration(file);
        nextPlotId = Math.max(0, data.getInt("next-plot-id", 0));
        plugin.getLogger().info("Loaded farmer data. Next plot ID: " + nextPlotId);
    }

    public synchronized FarmerProfile getOrCreate(UUID uuid) {
        FarmerProfile cached = profiles.get(uuid);
        if (cached != null) return cached;

        String path = "players." + uuid;
        ConfigurationSection section = data.getConfigurationSection(path);
        FarmerProfile profile;
        if (section == null) {
            profile = new FarmerProfile(
                    uuid, nextPlotId++,
                    plugin.getConfig().getInt("economy.starting-balance", 100),
                    0, 0, 0, false, false, false, false, false
            );
            profiles.put(uuid, profile);
            save();
            plugin.getLogger().info("Created a new farmer profile for " + uuid + ".");
            return profile;
        }

        int plotId;
        if (section.contains("plot-id")) {
            plotId = Math.max(0, section.getInt("plot-id"));
        } else {
            plotId = nextPlotId++;
        }
        nextPlotId = Math.max(nextPlotId, plotId + 1);
        profile = new FarmerProfile(
                uuid,
                plotId,
                section.getInt("coins", plugin.getConfig().getInt("economy.starting-balance", 100)),
                section.getInt("plot-x", 0),
                section.getInt("plot-z", 0),
                section.getInt("platform-y", 0),
                section.getBoolean("plot-created", false),
                section.getBoolean("personal-world-initialized", false),
                section.getBoolean("starter-hoe-received", false),
                section.getBoolean("tutorial-seen", false),
                section.getBoolean("land-prepared", false)
        );
        profiles.put(uuid, profile);
        return profile;
    }

    public synchronized void save() {
        if (data == null) return;
        data.set("next-plot-id", nextPlotId);
        for (FarmerProfile profile : profiles.values()) {
            String path = "players." + profile.getUuid();
            data.set(path + ".plot-id", profile.getPlotId());
            data.set(path + ".coins", profile.getCoins());
            data.set(path + ".plot-x", profile.getPlotX());
            data.set(path + ".plot-z", profile.getPlotZ());
            data.set(path + ".platform-y", profile.getPlatformY());
            data.set(path + ".plot-created", profile.hasPlotCreated());
            data.set(path + ".personal-world-initialized", profile.isPersonalWorldInitialized());
            data.set(path + ".starter-hoe-received", profile.hasStarterHoeReceived());
            data.set(path + ".tutorial-seen", profile.hasTutorialSeen());
            data.set(path + ".land-prepared", profile.isLandPrepared());
        }
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save farmers.yml.", exception);
        }
    }

    public File getFile() {
        return file;
    }
}
