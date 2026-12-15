package de.itzrealshiki.farm.world;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Level;

public final class FarmWorldManager {
    private static final String WORLD_PREFIX = "farm_";
    private static final int DECORATION_VERSION = 2;
    private final FarmSimulatorPlugin plugin;
    private final File decorationFile;
    private final YamlConfiguration decorations;

    public FarmWorldManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
        this.decorationFile = new File(plugin.getDataFolder(), "world-decorations.yml");
        this.decorations = YamlConfiguration.loadConfiguration(decorationFile);
    }

    public World getOrCreate(FarmerProfile profile) {
        String name = worldName(profile.getUuid());
        World world = Bukkit.getWorld(name);
        if (world == null) {
            WorldCreator creator = new WorldCreator(name)
                    .environment(World.Environment.NORMAL)
                    .type(WorldType.FLAT)
                    .generateStructures(false)
                    .seed(profile.getUuid().getMostSignificantBits());
            world = creator.createWorld();
        }
        if (world == null) {
            throw new IllegalStateException("Could not load personal farm world " + name + ".");
        }
        configure(world);
        ensureDecorated(world, profile.getUuid());
        return world;
    }

    public String worldName(UUID owner) {
        return WORLD_PREFIX + owner.toString().replace("-", "");
    }

    public boolean isFarmWorld(World world) {
        return world != null && world.getName().startsWith(WORLD_PREFIX);
    }

    public boolean isPlayersWorld(FarmerProfile profile, World world) {
        return world != null && world.getName().equals(worldName(profile.getUuid()));
    }

    public World getLoaded(UUID owner) {
        return Bukkit.getWorld(worldName(owner));
    }

    public void unloadWhenEmpty(World world) {
        if (world == null || !isFarmWorld(world)) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            World loaded = Bukkit.getWorld(world.getName());
            if (loaded == null || !loaded.getPlayers().isEmpty()) return;
            try {
                loaded.save();
                Bukkit.unloadWorld(loaded, true);
            } catch (RuntimeException exception) {
                plugin.diagnostics().error("Could not unload " + loaded.getName() + ".", exception);
            }
        }, 40L);
    }

    private void configure(World world) {
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        world.setTime(1000L);
        world.setStorm(false);
        world.setThundering(false);
        world.getWorldBorder().setCenter(0.0, 0.0);
        world.getWorldBorder().setSize(192.0);
    }

    private void ensureDecorated(World world, UUID owner) {
        String key = world.getName() + ".version";
        if (decorations.getInt(key, 0) >= DECORATION_VERSION) return;
        decorateLandscape(world, owner);
        decorations.set(key, DECORATION_VERSION);
        try {
            decorations.save(decorationFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE,
                    "Could not save world decoration version for " + world.getName(), exception);
        }
    }

    private void decorateLandscape(World world, UUID owner) {
        Random random = new Random(owner.getMostSignificantBits() ^ owner.getLeastSignificantBits());

        createGrove(world, -48, -42, 11, Material.OAK_LOG, Material.OAK_LEAVES, random);
        createGrove(world, 62, -42, 10, Material.BIRCH_LOG, Material.BIRCH_LEAVES, random);
        createGrove(world, -50, 48, 10, Material.SPRUCE_LOG, Material.SPRUCE_LEAVES, random);
        createGrove(world, 62, 48, 9, Material.OAK_LOG, Material.OAK_LEAVES, random);
        createGrove(world, -8, 63, 7, Material.BIRCH_LOG, Material.BIRCH_LEAVES, random);

        createFlowerMeadow(world, -30, -8, 15, random);
        createFlowerMeadow(world, 12, 49, 13, random);
        createFlowerMeadow(world, 58, 12, 13, random);
        createFlowerMeadow(world, 25, -48, 12, random);
        createHeath(world, -48, 8, random);
        createPond(world, -35, 40, random);
        createShrubPatch(world, 42, -25, random);
        createShrubPatch(world, -15, -52, random);
    }

    private void createGrove(World world, int centerX, int centerZ, int count,
                             Material log, Material leaves, Random random) {
        for (int i = 0; i < count; i++) {
            int x = centerX + random.nextInt(21) - 10;
            int z = centerZ + random.nextInt(21) - 10;
            createTree(world, x, z, log, leaves, 4 + random.nextInt(3));
        }
    }

    private void createTree(World world, int x, int z, Material log, Material leaves, int height) {
        int groundY = world.getHighestBlockYAt(x, z);
        Block ground = world.getBlockAt(x, groundY, z);
        if (!ground.getType().isSolid()) return;
        for (int y = 1; y <= height; y++) {
            world.getBlockAt(x, groundY + y, z).setType(log, false);
        }

        for (int dy = -2; dy <= 2; dy++) {
            int radius = dy == 2 ? 1 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) == radius && Math.abs(dz) == radius && dy != 0) continue;
                    Block block = world.getBlockAt(x + dx, groundY + height + dy, z + dz);
                    if (!block.getType().isAir()) continue;
                    block.setType(leaves, false);
                    if (block.getBlockData() instanceof Leaves leafData) {
                        leafData.setPersistent(true);
                        block.setBlockData(leafData, false);
                    }
                }
            }
        }
    }

    private void createFlowerMeadow(World world, int centerX, int centerZ, int radius, Random random) {
        Material[] flowers = {
                Material.POPPY, Material.DANDELION, Material.CORNFLOWER,
                Material.AZURE_BLUET, Material.OXEYE_DAISY, Material.PINK_TULIP,
                Material.ALLIUM, Material.TALL_GRASS, Material.FERN
        };
        for (int i = 0; i < radius * radius; i++) {
            int x = centerX + random.nextInt(radius * 2 + 1) - radius;
            int z = centerZ + random.nextInt(radius * 2 + 1) - radius;
            int y = world.getHighestBlockYAt(x, z);
            if (!world.getBlockAt(x, y, z).getType().isSolid()) continue;
            Block decoration = world.getBlockAt(x, y + 1, z);
            if (decoration.getType().isAir()) {
                decoration.setType(flowers[random.nextInt(flowers.length)], false);
            }
        }
    }

    private void createHeath(World world, int centerX, int centerZ, Random random) {
        for (int x = centerX - 10; x <= centerX + 10; x++) {
            for (int z = centerZ - 8; z <= centerZ + 8; z++) {
                if (random.nextDouble() > 0.38) continue;
                int y = world.getHighestBlockYAt(x, z);
                Block ground = world.getBlockAt(x, y, z);
                if (ground.getType() != Material.GRASS_BLOCK) continue;
                if (random.nextBoolean()) ground.setType(Material.COARSE_DIRT, false);
                Block plant = world.getBlockAt(x, y + 1, z);
                if (!plant.getType().isAir()) continue;
                if (random.nextInt(5) == 0) plant.setType(Material.ALLIUM, false);
                else if (random.nextBoolean()) plant.setType(Material.AZALEA, false);
                else plant.setType(Material.FLOWERING_AZALEA, false);
            }
        }
    }

    private void createPond(World world, int centerX, int centerZ, Random random) {
        int baseY = world.getHighestBlockYAt(centerX, centerZ);
        for (int x = centerX - 5; x <= centerX + 5; x++) {
            for (int z = centerZ - 4; z <= centerZ + 4; z++) {
                double edge = Math.abs(x - centerX) / 5.0 + Math.abs(z - centerZ) / 4.0;
                if (edge > 1.35) continue;
                Block ground = world.getBlockAt(x, baseY, z);
                if (edge < 0.95) {
                    ground.setType(Material.WATER, false);
                    world.getBlockAt(x, baseY - 1, z).setType(Material.CLAY, false);
                    if (random.nextInt(9) == 0) {
                        Block lily = world.getBlockAt(x, baseY + 1, z);
                        if (lily.getType().isAir()) lily.setType(Material.LILY_PAD, false);
                    }
                } else if (random.nextBoolean()) {
                    ground.setType(random.nextBoolean() ? Material.MOSSY_COBBLESTONE : Material.MUD, false);
                }
            }
        }
    }

    private void createShrubPatch(World world, int centerX, int centerZ, Random random) {
        for (int i = 0; i < 30; i++) {
            int x = centerX + random.nextInt(17) - 8;
            int z = centerZ + random.nextInt(17) - 8;
            int y = world.getHighestBlockYAt(x, z);
            if (world.getBlockAt(x, y, z).getType() != Material.GRASS_BLOCK) continue;
            Block shrub = world.getBlockAt(x, y + 1, z);
            if (!shrub.getType().isAir()) continue;
            shrub.setType(random.nextBoolean() ? Material.OAK_LEAVES : Material.AZALEA, false);
            if (shrub.getBlockData() instanceof Leaves leafData) {
                leafData.setPersistent(true);
                shrub.setBlockData(leafData, false);
            }
        }
    }
}
