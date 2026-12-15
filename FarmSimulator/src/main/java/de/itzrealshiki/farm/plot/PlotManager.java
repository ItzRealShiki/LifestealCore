package de.itzrealshiki.farm.plot;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class PlotManager {
    public static final int PLOT_SIZE = 5;

    private final FarmSimulatorPlugin plugin;

    public PlotManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    public void ensurePlot(FarmerProfile profile, World world) {
        if (profile.hasPlotCreated() && profile.isPersonalWorldInitialized()) {
            decoratePlot(world, profile);
            return;
        }

        int plotX = plugin.getConfig().getInt("world.personal-plot-x", 32);
        int plotZ = plugin.getConfig().getInt("world.personal-plot-z", 0);
        int highest = world.getHighestBlockYAt(plotX + 2, plotZ + 2);
        int platformY = Math.max(world.getMinHeight() + 5, highest + 1);

        profile.setPlot(plotX, plotZ, platformY);
        profile.setLandPrepared(false);
        buildPlot(profile, world);
        profile.setPersonalWorldInitialized(true);
        plugin.farmers().save();
    }

    private void buildPlot(FarmerProfile profile, World world) {
        int floorY = profile.getPlatformY();
        int plotX = profile.getPlotX();
        int plotZ = profile.getPlotZ();

        for (int x = plotX - 1; x <= plotX + PLOT_SIZE; x++) {
            for (int z = plotZ - 1; z <= plotZ + PLOT_SIZE; z++) {
                world.getBlockAt(x, floorY, z).setType(Material.SPRUCE_PLANKS, false);
                boolean field = x >= plotX && x < plotX + PLOT_SIZE
                        && z >= plotZ && z < plotZ + PLOT_SIZE;
                world.getBlockAt(x, floorY + 1, z)
                        .setType(field ? Material.DIRT : Material.OAK_PLANKS, false);
            }
        }

        for (int x : new int[]{plotX - 1, plotX + PLOT_SIZE}) {
            for (int z : new int[]{plotZ - 1, plotZ + PLOT_SIZE}) {
                world.getBlockAt(x, floorY + 2, z).setType(Material.OAK_FENCE, false);
            }
        }
        decoratePlot(world, profile);
        plugin.getLogger().info("Created personal 5x5 farm for " + profile.getUuid()
                + " in " + world.getName() + ".");
    }


    private void decoratePlot(World world, FarmerProfile profile) {
        int floorY = profile.getPlatformY();
        int plotX = profile.getPlotX();
        int plotZ = profile.getPlotZ();
        // Lighting posts stay outside the 5x5 crop surface.
        for (int x : new int[]{plotX - 1, plotX + PLOT_SIZE}) {
            for (int z : new int[]{plotZ - 1, plotZ + PLOT_SIZE}) {
                for (int y = floorY + 2; y <= floorY + 3; y++) {
                    world.getBlockAt(x, y, z).setType(Material.SPRUCE_FENCE, false);
                }
                world.getBlockAt(x, floorY + 4, z).setType(Material.LANTERN, false);
            }
        }
        // A small scarecrow and hay bales make the starter field recognizable.
        int scarecrowX = plotX + PLOT_SIZE + 2;
        int scarecrowZ = plotZ + 2;
        world.getBlockAt(scarecrowX, floorY + 1, scarecrowZ).setType(Material.SPRUCE_FENCE, false);
        world.getBlockAt(scarecrowX, floorY + 2, scarecrowZ).setType(Material.SPRUCE_FENCE, false);
        world.getBlockAt(scarecrowX, floorY + 3, scarecrowZ).setType(Material.HAY_BLOCK, false);
        world.getBlockAt(scarecrowX - 1, floorY + 2, scarecrowZ).setType(Material.SPRUCE_FENCE, false);
        world.getBlockAt(scarecrowX + 1, floorY + 2, scarecrowZ).setType(Material.SPRUCE_FENCE, false);
        world.getBlockAt(scarecrowX, floorY + 4, scarecrowZ).setType(Material.CARVED_PUMPKIN, false);
        world.getBlockAt(plotX + PLOT_SIZE + 1, floorY + 1, plotZ + 1).setType(Material.HAY_BLOCK, false);
        world.getBlockAt(plotX + PLOT_SIZE + 1, floorY + 1, plotZ + 3).setType(Material.HAY_BLOCK, false);
    }

    public boolean isInsidePlot(FarmerProfile profile, Location location, World world) {
        if (location.getWorld() == null || !location.getWorld().equals(world)) return false;
        int x = location.getBlockX();
        int z = location.getBlockZ();
        return x >= profile.getPlotX() && x < profile.getPlotX() + PLOT_SIZE
                && z >= profile.getPlotZ() && z < profile.getPlotZ() + PLOT_SIZE
                && location.getBlockY() == profile.getPlatformY() + 1;
    }

    public int countFarmland(FarmerProfile profile, World world) {
        int count = 0;
        int y = profile.getPlatformY() + 1;
        for (int x = profile.getPlotX(); x < profile.getPlotX() + PLOT_SIZE; x++) {
            for (int z = profile.getPlotZ(); z < profile.getPlotZ() + PLOT_SIZE; z++) {
                Block block = world.getBlockAt(x, y, z);
                if (block.getType() == Material.FARMLAND) count++;
            }
        }
        return count;
    }

    public Location getPlotSpawn(FarmerProfile profile, World world) {
        return new Location(world,
                profile.getPlotX() + 2.5,
                profile.getPlatformY() + 2.0,
                profile.getPlotZ() + 2.5,
                180.0f, 0.0f);
    }
}
