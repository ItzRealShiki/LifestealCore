package de.itzrealshiki.raft.game;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import de.itzrealshiki.raft.data.PlayerProfile;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class RaftManager {
    private final RaftSurvivalPlugin plugin;
    private final NamespacedKey starterBarrelKey;

    public RaftManager(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
        this.starterBarrelKey = new NamespacedKey(plugin, "starter_barrel_supplies_created");
    }

    public void createStarterRaft(PlayerProfile profile) {
        if (profile.hasStarted()) {
            repairStarterBarrel(profile, false);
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
        if (barrelBlock.getType() != Material.BARREL) {
            barrelBlock.setType(Material.BARREL, false);
        }
        boolean supplied = repairStarterBarrel(profile, true);
        if (!supplied) {
            plugin.diagnostics().error("Starter barrel could not be initialized for raft at "
                    + profile.getOriginX() + "," + profile.getOriginZ() + ".", null);
        }

        profile.addRaftBlocks(size * size);
        profile.setStarted(true);
        profile.setStarterSuppliesChecked(true);
        plugin.profiles().save();
    }

    /**
     * Adds the starter items only if the barrel has never been initialized and is empty.
     * With force=true an administrator can repair an empty barrel even if its marker exists.
     * Non-empty inventories are never cleared or overwritten.
     */
    public boolean repairStarterBarrel(PlayerProfile profile, boolean force) {
        int size = Math.max(3, plugin.getConfig().getInt("raft.starter-size", 3));
        if (size % 2 == 0) size++;
        int radius = size / 2;
        int barrelY = plugin.seaLevel() + 2;
        Block barrelBlock = plugin.oceanWorld().getBlockAt(
                profile.getOriginX() + radius, barrelY, profile.getOriginZ() + radius);

        if (barrelBlock.getType() != Material.BARREL) {
            barrelBlock.setType(Material.BARREL, false);
        }
        if (!(barrelBlock.getState() instanceof Barrel barrel)) {
            plugin.diagnostics().error("Starter barrel block state is not a Barrel at " + barrelBlock.getLocation(), null);
            return false;
        }

        Inventory snapshot = barrel.getSnapshotInventory();
        boolean marked = barrel.getPersistentDataContainer().has(starterBarrelKey, PersistentDataType.BYTE);

        if (!snapshot.isEmpty()) {
            if (!marked) {
                barrel.getPersistentDataContainer().set(starterBarrelKey, PersistentDataType.BYTE, (byte) 1);
                if (!barrel.update(true, true)) {
                    plugin.diagnostics().warning("Could not save starter barrel marker at " + barrelBlock.getLocation());
                    return false;
                }
            }
            return true;
        }

        if (marked && !force) {
            return true;
        }

        snapshot.clear();
        ItemStack[] supplies = createStarterSupplies();
        for (int slot = 0; slot < supplies.length; slot++) {
            snapshot.setItem(slot, supplies[slot]);
        }
        barrel.getPersistentDataContainer().set(starterBarrelKey, PersistentDataType.BYTE, (byte) 1);

        if (!barrel.update(true, true)) {
            plugin.diagnostics().error("Barrel update returned false while saving starter supplies at "
                    + barrelBlock.getLocation(), null);
            return false;
        }

        if (!(barrelBlock.getState() instanceof Barrel savedBarrel)
                || savedBarrel.getInventory().isEmpty()) {
            plugin.diagnostics().error("Starter barrel update returned, but verification found an empty inventory at "
                    + barrelBlock.getLocation(), null);
            return false;
        }

        plugin.diagnostics().info("Starter barrel initialized and verified at "
                + barrelBlock.getX() + "," + barrelBlock.getY() + "," + barrelBlock.getZ()
                + " for raft origin " + profile.getOriginX() + "," + profile.getOriginZ()
                + (force ? " (administrator repair)." : "."));
        profile.setStarterSuppliesChecked(true);
        plugin.profiles().save();
        return true;
    }

    private ItemStack[] createStarterSupplies() {
        return new ItemStack[] {
                plugin.items().createResource("raft_plank", plugin.getConfig().getInt("raft.starter-planks", 20)),
                new ItemStack(Material.FISHING_ROD),
                plugin.items().createResource("drift_net", 1),
                plugin.items().createFreshWater(plugin.getConfig().getInt("raft.starter-water", 3)),
                new ItemStack(Material.GLASS_BOTTLE, 3),
                plugin.items().createResource("driftwood", 6),
                plugin.items().createResource("scrap", 4),
                plugin.items().createResource("plastic", 2)
        };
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
