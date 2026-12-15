package de.itzrealshiki.farm.growth;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;

public final class FarmCropGrowthManager {
    private static final Map<Material, Integer> DEFAULT_GROWTH_SECONDS = Map.of(
            Material.WHEAT, 12,
            Material.CARROTS, 24,
            Material.BEETROOTS, 30,
            Material.POTATOES, 40
    );

    private final FarmSimulatorPlugin plugin;
    private final File file;
    private final Map<String, CropRecord> crops = new LinkedHashMap<>();
    private YamlConfiguration data;
    private BukkitTask growthTask;

    public FarmCropGrowthManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "crop-growth.yml");
    }

    public void load() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            throw new IllegalStateException("Could not create FarmSimulator data folder.");
        }

        data = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = data.getConfigurationSection("crops");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String path = "crops." + id;
                String world = data.getString(path + ".world");
                String materialName = data.getString(path + ".material");
                Material material = materialName == null ? null : Material.matchMaterial(materialName);
                if (world == null || material == null) continue;

                CropRecord record = new CropRecord(
                        world,
                        data.getInt(path + ".x"),
                        data.getInt(path + ".y"),
                        data.getInt(path + ".z"),
                        material,
                        data.getLong(path + ".planted-at", System.currentTimeMillis())
                );
                crops.put(id, record);
            }
        }

        growthTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        plugin.getLogger().info("Loaded " + crops.size() + " growing crop(s).");
    }

    public void startGrowth(Block cropBlock) {
        if (!(cropBlock.getBlockData() instanceof Ageable ageable)) return;

        ageable.setAge(0);
        cropBlock.setBlockData(ageable, false);

        String id = key(cropBlock);
        crops.put(id, new CropRecord(
                cropBlock.getWorld().getName(),
                cropBlock.getX(),
                cropBlock.getY(),
                cropBlock.getZ(),
                cropBlock.getType(),
                System.currentTimeMillis()
        ));
        save();
    }

    public void remove(Block cropBlock) {
        if (crops.remove(key(cropBlock)) != null) {
            save();
        }
    }

    private void tick() {
        if (crops.isEmpty()) return;
        long now = System.currentTimeMillis();
        boolean changed = false;

        Iterator<Map.Entry<String, CropRecord>> iterator = crops.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, CropRecord> entry = iterator.next();
            CropRecord record = entry.getValue();
            World world = Bukkit.getWorld(record.world());
            if (world == null) continue;

            Block block = world.getBlockAt(record.x(), record.y(), record.z());
            if (block.getType() != record.material()
                    || !(block.getBlockData() instanceof Ageable ageable)) {
                iterator.remove();
                changed = true;
                continue;
            }

            int durationSeconds = growthTime(record.material());
            long elapsedMillis = Math.max(0L, now - record.plantedAt());
            double progress = Math.min(1.0, elapsedMillis / (durationSeconds * 1000.0));
            int targetAge = progress >= 1.0
                    ? ageable.getMaximumAge()
                    : (int) Math.floor(progress * ageable.getMaximumAge());

            if (targetAge != ageable.getAge()) {
                ageable.setAge(targetAge);
                block.setBlockData(ageable, false);
            }

            if (targetAge >= ageable.getMaximumAge()) {
                iterator.remove();
                changed = true;
            }
        }

        if (changed) save();
    }

    private int growthTime(Material material) {
        int fallback = DEFAULT_GROWTH_SECONDS.getOrDefault(material, 30);
        return Math.max(1, plugin.getConfig().getInt(
                "growth.times-seconds." + material.name(), fallback));
    }

    private String key(Block block) {
        return block.getWorld().getName() + "_" + block.getX()
                + "_" + block.getY() + "_" + block.getZ();
    }

    private synchronized void save() {
        if (data == null) return;
        data.set("crops", null);

        for (Map.Entry<String, CropRecord> entry : crops.entrySet()) {
            String path = "crops." + entry.getKey();
            CropRecord record = entry.getValue();
            data.set(path + ".world", record.world());
            data.set(path + ".x", record.x());
            data.set(path + ".y", record.y());
            data.set(path + ".z", record.z());
            data.set(path + ".material", record.material().name());
            data.set(path + ".planted-at", record.plantedAt());
        }

        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save crop growth data.", exception);
        }
    }

    public void close() {
        if (growthTask != null) growthTask.cancel();
        save();
    }

    private record CropRecord(String world, int x, int y, int z,
                              Material material, long plantedAt) { }
}
