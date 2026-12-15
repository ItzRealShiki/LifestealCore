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

    public void ensurePlot(FarmerProfile profile) {
        if (profile.hasPlotCreated()) {
            return;
        }

        int columns = Math.max(1, plugin.getConfig().getInt("world.plot-columns", 8));
        int spacing = Math.max(12, plugin.getConfig().getInt("world.plot-spacing", 16));
        int startX = plugin.getConfig().getInt("world.plot-start-x", 128);
        int startZ = plugin.getConfig().getInt("world.plot-start-z", 128);
        int column = profile.getPlotId() % columns;
        int row = profile.getPlotId() / columns;
        int plotX = startX + column * spacing;
        int plotZ = startZ + row * spacing;

        World world = plugin.farmWorld();
        int highest = world.getHighestBlockYAt(plotX + 2, plotZ + 2);
        int platformY = Math.max(world.getMinHeight() + 5, highest + 1);

        profile.setPlot(plotX, plotZ, platformY);
        buildPlot(profile);
        plugin.farmers().save();
    }

    private void buildPlot(FarmerProfile profile) {
        World world = plugin.farmWorld();
        int floorY = profile.getPlatformY();
        int plotX = profile.getPlotX();
        int plotZ = profile.getPlotZ();

        // A 7x7 foundation supports the 5x5 dirt field and a wooden border.
        for (int x = plotX - 1; x <= plotX + PLOT_SIZE; x++) {
            for (int z = plotZ - 1; z <= plotZ + PLOT_SIZE; z++) {
                world.getBlockAt(x, floorY, z).setType(Material.SPRUCE_PLANKS, false);
                boolean field = x >= plotX && x < plotX + PLOT_SIZE
                        && z >= plotZ && z < plotZ + PLOT_SIZE;
                world.getBlockAt(x, floorY + 1, z)
                        .setType(field ? Material.DIRT : Material.OAK_PLANKS, false);
            }
        }

        // Four fence posts make the personal plot easy to recognize.
        for (int x : new int[]{plotX - 1, plotX + PLOT_SIZE}) {
            for (int z : new int[]{plotZ - 1, plotZ + PLOT_SIZE}) {
                world.getBlockAt(x, floorY + 2, z).setType(Material.OAK_FENCE, false);
            }
        }
        plugin.getLogger().info("Created 5x5 starter field for " + profile.getUuid()
                + " at " + plotX + "," + (floorY + 1) + "," + plotZ + ".");
    }

    public boolean isInsidePlot(FarmerProfile profile, Location location) {
        if (location.getWorld() == null || !location.getWorld().equals(plugin.farmWorld())) return false;
        int x = location.getBlockX();
        int z = location.getBlockZ();
        return x >= profile.getPlotX() && x < profile.getPlotX() + PLOT_SIZE
                && z >= profile.getPlotZ() && z < profile.getPlotZ() + PLOT_SIZE
                && location.getBlockY() == profile.getPlatformY() + 1;
    }

    public int countFarmland(FarmerProfile profile) {
        int count = 0;
        int y = profile.getPlatformY() + 1;
        for (int x = profile.getPlotX(); x < profile.getPlotX() + PLOT_SIZE; x++) {
            for (int z = profile.getPlotZ(); z < profile.getPlotZ() + PLOT_SIZE; z++) {
                Block block = plugin.farmWorld().getBlockAt(x, y, z);
                if (block.getType() == Material.FARMLAND) count++;
            }
        }
        return count;
    }

    public Location getPlotSpawn(FarmerProfile profile) {
        return new Location(plugin.farmWorld(),
                profile.getPlotX() + 2.5,
                profile.getPlatformY() + 2.0,
                profile.getPlotZ() + 2.5,
                180.0f, 0.0f);
    }
}
