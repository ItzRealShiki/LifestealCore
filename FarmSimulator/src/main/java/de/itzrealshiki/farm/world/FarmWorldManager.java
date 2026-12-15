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

import java.util.Random;
import java.util.UUID;

public final class FarmWorldManager {
    private static final String WORLD_PREFIX = "farm_";
    private final FarmSimulatorPlugin plugin;

    public FarmWorldManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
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
        if (!profile.isPersonalWorldInitialized()) {
            decorateLandscape(world, profile.getUuid());
        }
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
        // CropGrowthManager controls crop age, not vanilla random ticks.
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        world.setTime(1000L);
        world.setStorm(false);
        world.setThundering(false);
        world.getWorldBorder().setCenter(0.0, 0.0);
        world.getWorldBorder().setSize(192.0);
    }

    private void decorateLandscape(World world, UUID owner) {
        Random random = new Random(owner.getMostSignificantBits() ^ owner.getLeastSignificantBits());

        createGrove(world, -48, -42, 10, Material.OAK_LOG, Material.OAK_LEAVES, random);
        createGrove(world, 62, -42, 9, Material.BIRCH_LOG, Material.BIRCH_LEAVES, random);
        createGrove(world, -50, 48, 9, Material.SPRUCE_LOG, Material.SPRUCE_LEAVES, random);
        createGrove(world, 62, 48, 8, Material.OAK_LOG, Material.OAK_LEAVES, random);

        createFlowerMeadow(world, -30, -8, 13, random);
        createFlowerMeadow(world, 12, 49, 12, random);
        createFlowerMeadow(world, 58, 12, 12, random);
        createHeath(world, -48, 8, random);
        createPond(world, -35, 40);
    }

    private void createGrove(World world, int centerX, int centerZ, int trees,
                             Material log, Material leaves, Random random) {
        for (int i = 0; i < trees; i++) {
            int x = centerX + random.nextInt(19) - 9;
            int z = centerZ + random.nextInt(19) - 9;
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
                    int leafY = groundY + height + dy;
                    Block block = world.getBlockAt(x + dx, leafY, z + dz);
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
        for (int i = 0; i < radius * radius / 2; i++) {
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
        for (int x = centerX - 9; x <= centerX + 9; x++) {
            for (int z = centerZ - 7; z <= centerZ + 7; z++) {
                if (random.nextDouble() > 0.34) continue;
                int y = world.getHighestBlockYAt(x, z);
                Block ground = world.getBlockAt(x, y, z);
                if (ground.getType() != Material.GRASS_BLOCK) continue;
                if (random.nextBoolean()) ground.setType(Material.COARSE_DIRT, false);
                Block plant = world.getBlockAt(x, y + 1, z);
                if (!plant.getType().isAir()) continue;
                if (random.nextInt(4) == 0) {
                    plant.setType(Material.ALLIUM, false);
                } else if (random.nextBoolean()) {
                    plant.setType(Material.FLOWERING_AZALEA, false);
                } else {
                    plant.setType(Material.AZALEA, false);
                }
            }
        }
    }

    private void createPond(World world, int centerX, int centerZ) {
        int baseY = world.getHighestBlockYAt(centerX, centerZ);
        for (int x = centerX - 4; x <= centerX + 4; x++) {
            for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                double edge = Math.abs(x - centerX) / 4.0 + Math.abs(z - centerZ) / 3.0;
                if (edge > 1.35) continue;
                Block ground = world.getBlockAt(x, baseY, z);
                ground.setType(edge < 0.9 ? Material.WATER : Material.MUD, false);
                if (edge < 0.9) {
                    world.getBlockAt(x, baseY - 1, z).setType(Material.CLAY, false);
                }
            }
        }
    }
}
