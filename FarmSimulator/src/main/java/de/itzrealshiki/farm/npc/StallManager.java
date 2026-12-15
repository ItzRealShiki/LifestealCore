package de.itzrealshiki.farm.npc;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.persistence.PersistentDataType;

import java.util.UUID;

public final class StallManager {
    public static final String SHOP = "shop";
    public static final String SELL = "sell";

    private final FarmSimulatorPlugin plugin;

    public StallManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    public void setup(World world, UUID owner) {
        int groundY = world.getHighestBlockYAt(0, 0);
        int floorY = groundY + 1;
        buildPlaza(world, floorY);
        buildStall(world, floorY, -4, 0);
        buildStall(world, floorY, 4, 0);
        ensureNpc(world, owner, SHOP, floorY, -4);
        ensureNpc(world, owner, SELL, floorY, 4);

        // A short path connects the market to the personal 5x5 field.
        for (int x = 9; x <= 30; x++) {
            for (int z = -1; z <= 1; z++) {
                world.getBlockAt(x, floorY, z).setType(Material.COARSE_DIRT, false);
            }
        }
        world.setSpawnLocation(0, floorY + 1, 7);
    }

    private void buildPlaza(World world, int floorY) {
        for (int x = -9; x <= 9; x++) {
            for (int z = -7; z <= 9; z++) {
                world.getBlockAt(x, floorY, z).setType(Material.SMOOTH_STONE, false);
            }
        }
        for (int z = 10; z <= 16; z++) {
            for (int x = -1; x <= 1; x++) {
                world.getBlockAt(x, floorY, z).setType(Material.SPRUCE_PLANKS, false);
            }
        }
        world.getBlockAt(-4, floorY + 1, 6).setType(Material.OAK_SIGN, false);
        world.getBlockAt(4, floorY + 1, 6).setType(Material.OAK_SIGN, false);
    }

    private void buildStall(World world, int floorY, int centerX, int centerZ) {
        for (int x = centerX - 2; x <= centerX + 2; x++) {
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                world.getBlockAt(x, floorY, z).setType(Material.SPRUCE_PLANKS, false);
            }
        }

        for (int y = floorY + 1; y <= floorY + 3; y++) {
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                world.getBlockAt(centerX - 2, y, z).setType(Material.OAK_FENCE, false);
                world.getBlockAt(centerX + 2, y, z).setType(Material.OAK_FENCE, false);
            }
            for (int x = centerX - 2; x <= centerX + 2; x++) {
                world.getBlockAt(x, y, centerZ - 2).setType(Material.SPRUCE_PLANKS, false);
            }
        }

        for (int x = centerX - 2; x <= centerX + 2; x++) {
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                world.getBlockAt(x, floorY + 4, z).setType(Material.SPRUCE_SLAB, false);
            }
        }

        for (int x = centerX - 1; x <= centerX + 1; x++) {
            world.getBlockAt(x, floorY + 1, centerZ + 2).setType(Material.BARREL, false);
        }
        world.getBlockAt(centerX, floorY + 1, centerZ - 1).setType(Material.LANTERN, false);
    }

    private void ensureNpc(World world, UUID owner, String role, int floorY, int centerX) {
        boolean exists = world.getEntities().stream()
                .filter(entity -> entity instanceof Villager)
                .map(entity -> (Villager) entity)
                .anyMatch(villager -> role.equals(villager.getPersistentDataContainer()
                        .get(plugin.npcRoleKey(), PersistentDataType.STRING))
                        && owner.toString().equals(villager.getPersistentDataContainer()
                        .get(plugin.npcOwnerKey(), PersistentDataType.STRING)));
        if (exists) return;

        Location location = new Location(world, centerX + 0.5, floorY + 1.0, 0.5);
        Villager villager = (Villager) world.spawnEntity(location, EntityType.VILLAGER);
        villager.setAI(false);
        villager.setInvulnerable(true);
        villager.setSilent(true);
        villager.setPersistent(true);
        villager.setCollidable(false);
        villager.setProfession(role.equals(SHOP) ? Villager.Profession.FARMER : Villager.Profession.BUTCHER);
        villager.setVillagerLevel(5);
        villager.customName(Component.text(
                role.equals(SHOP) ? "Farmer's Shop" : "Crop Buyer",
                role.equals(SHOP) ? NamedTextColor.GREEN : NamedTextColor.GOLD));
        villager.setCustomNameVisible(true);
        villager.getPersistentDataContainer().set(plugin.npcRoleKey(), PersistentDataType.STRING, role);
        villager.getPersistentDataContainer().set(plugin.npcOwnerKey(), PersistentDataType.STRING, owner.toString());
    }

    public void openInteraction(Entity entity, Player player) {
        if (!(entity instanceof Villager villager)) return;
        String owner = villager.getPersistentDataContainer()
                .get(plugin.npcOwnerKey(), PersistentDataType.STRING);
        if (!player.getUniqueId().toString().equals(owner)) return;

        String role = villager.getPersistentDataContainer()
                .get(plugin.npcRoleKey(), PersistentDataType.STRING);
        if (SHOP.equals(role)) {
            plugin.guis().openShop(player);
        } else if (SELL.equals(role)) {
            plugin.guis().openSell(player);
        }
    }
}
