package de.itzrealshiki.raft.data;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ProfileStore {
    private final RaftSurvivalPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerProfile> cache = new HashMap<>();
    private YamlConfiguration data;

    public ProfileStore(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "profiles.yml");
    }

    public void load() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create the RaftSurvival data folder.");
        }
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public synchronized PlayerProfile getOrCreate(UUID uuid) {
        PlayerProfile cached = cache.get(uuid);
        if (cached != null) return cached;

        String path = "players." + uuid;
        PlayerProfile profile;
        if (data.contains(path)) {
            profile = new PlayerProfile(
                    data.getInt(path + ".origin-x"),
                    data.getInt(path + ".origin-z"),
                    data.getInt(path + ".thirst", 100),
                    data.getInt(path + ".hunger", 100),
                    data.getInt(path + ".raft-blocks", 0),
                    data.getBoolean(path + ".started", false),
                    data.getBoolean(path + ".starter-supplies-checked", false)
            );
        } else {
            int index = data.getInt("meta.next-index", 0);
            int spacing = Math.max(32, plugin.getConfig().getInt("world.raft-spacing", 64));
            int columns = 64;
            int originX = (index % columns) * spacing;
            int originZ = (index / columns) * spacing;
            profile = new PlayerProfile(originX, originZ, 100, 100, 0, false, false);
            data.set("meta.next-index", index + 1);
        }
        cache.put(uuid, profile);
        return profile;
    }

    public synchronized void save() {
        if (data == null) return;
        for (Map.Entry<UUID, PlayerProfile> entry : cache.entrySet()) {
            String path = "players." + entry.getKey();
            PlayerProfile profile = entry.getValue();
            data.set(path + ".origin-x", profile.getOriginX());
            data.set(path + ".origin-z", profile.getOriginZ());
            data.set(path + ".thirst", profile.getThirst());
            data.set(path + ".hunger", profile.getHunger());
            data.set(path + ".raft-blocks", profile.getRaftBlocks());
            data.set(path + ".started", profile.hasStarted());
            data.set(path + ".starter-supplies-checked", profile.hasStarterSuppliesChecked());
        }
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not save player profiles: " + exception.getMessage());
        }
    }
}
