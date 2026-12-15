package de.itzrealshiki.raft.game;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import de.itzrealshiki.raft.data.PlayerProfile;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class RaftManager {
    private final RaftSurvivalPlugin plugin;

    public RaftManager(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
    }

    public void createStarterRaft(PlayerProfile profile) {
        if (profile.hasStarted()) {
            repairStarterSuppliesOnce(profile);
            return;
        }

        World world = plugin.oceanWorld();
        int platformY = plugin.seaLevel() + 1;
        int size = Math.max(3, plugin.getConfig().getInt("raft.starter-size", 3));
        if (size % 2 == 0) size++;
        int radius = size / 2;

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                world.getBlockAt(profile.getOriginX() + x, platformY, profile.getOriginZ() + z)
                        .setType(Material.SPRUCE_PLANKS, false);
            }
        }

        Block barrelBlock = world.getBlockAt(profile.getOriginX() + radius, platformY + 1, profile.getOriginZ() + radius);
        fillStarterBarrel(barrelBlock, true);

        profile.addRaftBlocks(size * size);
        profile.setStarted(true);
        profile.setStarterSuppliesChecked(true);
        plugin.profiles().save();
    }

    private void repairStarterSuppliesOnce(PlayerProfile profile) {
        if (profile.hasStarterSuppliesChecked()) return;

        int size = Math.max(3, plugin.getConfig().getInt("raft.starter-size", 3));
        if (size % 2 == 0) size++;
        int radius = size / 2;
        int barrelY = plugin.seaLevel() + 2;
        Block barrelBlock = plugin.oceanWorld().getBlockAt(
                profile.getOriginX() + radius, barrelY, profile.getOriginZ() + radius);

        if (barrelBlock.getType() == Material.BARREL) {
            Barrel barrel = (Barrel) barrelBlock.getState();
            Inventory inventory = barrel.getInventory();
            if (inventory.isEmpty()) {
                addStarterItems(inventory);
                barrel.update(true, true);
                plugin.getLogger().info("Repaired the empty starter barrel for profile at "
                        + profile.getOriginX() + ", " + profile.getOriginZ());
            }
        } else if (barrelBlock.getType().isAir()) {
            fillStarterBarrel(barrelBlock, true);
        }

        profile.setStarterSuppliesChecked(true);
        plugin.profiles().save();
    }

    private void fillStarterBarrel(Block barrelBlock, boolean clearFirst) {
        barrelBlock.setType(Material.BARREL, false);
        if (!(barrelBlock.getState() instanceof Barrel barrel)) {
            plugin.getLogger().severe("Could not create the starter barrel at " + barrelBlock.getLocation());
            return;
        }
        Inventory inventory = barrel.getInventory();
        if (clearFirst) inventory.clear();
        addStarterItems(inventory);
        if (!barrel.update(true, true)) {
            plugin.getLogger().warning("Could not persist starter barrel inventory at " + barrelBlock.getLocation());
        }
    }

    private void addStarterItems(Inventory inventory) {
        inventory.addItem(
                plugin.items().createResource("raft_plank", plugin.getConfig().getInt("raft.starter-planks", 20)),
                new ItemStack(Material.FISHING_ROD),
                plugin.items().createResource("drift_net", 1),
                plugin.items().createFreshWater(plugin.getConfig().getInt("raft.starter-water", 3)),
                new ItemStack(Material.GLASS_BOTTLE, 3),
                plugin.items().createResource("driftwood", 6),
                plugin.items().createResource("scrap", 4),
                plugin.items().createResource("plastic", 2)
        );
    }

    public Location spawnLocation(PlayerProfile profile) {
        return new Location(plugin.oceanWorld(), profile.getOriginX() + 0.5,
                plugin.seaLevel() + 2.0, profile.getOriginZ() + 0.5, 0.0f, 0.0f);
    }

    public boolean isBuildLocationAllowed(PlayerProfile profile, Location location) {
        if (location.getWorld() == null || !location.getWorld().equals(plugin.oceanWorld())) return false;
        int dx = location.getBlockX() - profile.getOriginX();
        int dz = location.getBlockZ() - profile.getOriginZ();
        int radius = plugin.buildRadius();
        int minY = plugin.seaLevel() + 1;
        int maxY = minY + 32;
        return dx * dx + dz * dz <= radius * radius
                && location.getBlockY() >= minY && location.getBlockY() <= maxY;
    }
}
