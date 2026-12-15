package de.itzrealshiki.farm.npc;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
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
        int floorY = world.getHighestBlockYAt(0, 0) + 1;
        buildPlaza(world, floorY);
        buildStall(world, floorY, -4, 0, Material.LIME_WOOL, Material.GREEN_WOOL);
        buildStall(world, floorY, 4, 0, Material.YELLOW_WOOL, Material.ORANGE_WOOL);
        buildMarketDetails(world, floorY);
        buildPathToField(world, floorY);
        ensureNpc(world, owner, SHOP, floorY, -4);
        ensureNpc(world, owner, SELL, floorY, 4);
        world.setSpawnLocation(0, floorY + 1, 7);
    }

    private void buildPlaza(World world, int floorY) {
        for (int x = -10; x <= 10; x++) {
            for (int z = -9; z <= 10; z++) {
                Material floor;
                if (Math.abs(x) == 10 || z == -9 || z == 10) floor = Material.COBBLESTONE;
                else if (Math.abs(x) <= 2 || (Math.abs(z) <= 1 && x >= -8 && x <= 8)) {
                    floor = ((x + z) & 1) == 0 ? Material.STONE_BRICKS : Material.POLISHED_ANDESITE;
                } else {
                    floor = ((x * 3 + z) & 3) == 0 ? Material.ANDESITE : Material.SMOOTH_STONE;
                }
                world.getBlockAt(x, floorY, z).setType(floor, false);
            }
        }
        for (int z = 10; z <= 16; z++) {
            for (int x = -1; x <= 1; x++) world.getBlockAt(x, floorY, z).setType(Material.SPRUCE_PLANKS, false);
        }
    }

    private void buildStall(World world, int floorY, int centerX, int centerZ,
                            Material mainAwning, Material accentAwning) {
        for (int x = centerX - 2; x <= centerX + 2; x++) {
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                world.getBlockAt(x, floorY, z).setType(Material.SPRUCE_PLANKS, false);
            }
        }
        for (int x : new int[]{centerX - 2, centerX + 2}) {
            for (int z : new int[]{centerZ - 2, centerZ + 2}) {
                for (int y = floorY + 1; y <= floorY + 4; y++) {
                    world.getBlockAt(x, y, z).setType(Material.STRIPPED_SPRUCE_LOG, false);
                }
            }
        }
        for (int x = centerX - 1; x <= centerX + 1; x++) {
            for (int y = floorY + 1; y <= floorY + 3; y++) {
                world.getBlockAt(x, y, centerZ - 2).setType(Material.SPRUCE_PLANKS, false);
            }
            world.getBlockAt(x, floorY + 1, centerZ + 2).setType(Material.SPRUCE_SLAB, false);
            world.getBlockAt(x, floorY + 2, centerZ + 2).setType(Material.SPRUCE_TRAPDOOR, false);
            world.getBlockAt(x, floorY + 1, centerZ + 1).setType(Material.BARREL, false);
        }
        // Striped canopies make the Shop and Buyer booths easy to recognize.
        for (int x = centerX - 2; x <= centerX + 2; x++) {
            Material stripe = ((x - (centerX - 2)) & 1) == 0 ? mainAwning : accentAwning;
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                world.getBlockAt(x, floorY + 4, z).setType(stripe, false);
            }
        }
        // Keep the villager's standing space clear; the lantern hangs near the rear corner.
        world.getBlockAt(centerX - 1, floorY + 3, centerZ - 1).setType(Material.IRON_BARS, false);
        world.getBlockAt(centerX - 1, floorY + 2, centerZ - 1).setType(Material.LANTERN, false);
        world.getBlockAt(centerX - 1, floorY + 3, centerZ + 2).setType(Material.SPRUCE_TRAPDOOR, false);
        world.getBlockAt(centerX + 1, floorY + 3, centerZ + 2).setType(Material.SPRUCE_TRAPDOOR, false);
    }

    private void buildMarketDetails(World world, int floorY) {
        buildLampPost(world, -9, -7, floorY);
        buildLampPost(world, 9, -7, floorY);
        buildLampPost(world, -9, 8, floorY);
        buildLampPost(world, 9, 8, floorY);
        buildPlanter(world, -8, 3, floorY, Material.POPPY);
        buildPlanter(world, 8, 3, floorY, Material.DANDELION);
        buildPlanter(world, -8, -5, floorY, Material.CORNFLOWER);
        buildPlanter(world, 8, -5, floorY, Material.OXEYE_DAISY);
        world.getBlockAt(-7, floorY + 1, 1).setType(Material.HAY_BLOCK, false);
        world.getBlockAt(-7, floorY + 2, 1).setType(Material.HAY_BLOCK, false);
        world.getBlockAt(7, floorY + 1, 1).setType(Material.HAY_BLOCK, false);
        world.getBlockAt(7, floorY + 1, -1).setType(Material.COMPOSTER, false);
        for (int x = -2; x <= 2; x++) world.getBlockAt(x, floorY + 1, 9).setType(Material.SPRUCE_SLAB, false);
        world.getBlockAt(-3, floorY + 1, 9).setType(Material.SPRUCE_FENCE, false);
        world.getBlockAt(3, floorY + 1, 9).setType(Material.SPRUCE_FENCE, false);
    }

    private void buildPlanter(World world, int x, int z, int floorY, Material flower) {
        world.getBlockAt(x, floorY + 1, z).setType(Material.COMPOSTER, false);
        world.getBlockAt(x, floorY + 2, z).setType(flower, false);
        world.getBlockAt(x - 1, floorY + 1, z).setType(Material.OAK_LEAVES, false);
        world.getBlockAt(x + 1, floorY + 1, z).setType(Material.OAK_LEAVES, false);
    }

    private void buildLampPost(World world, int x, int z, int floorY) {
        world.getBlockAt(x, floorY + 1, z).setType(Material.COBBLESTONE_WALL, false);
        for (int y = floorY + 2; y <= floorY + 4; y++) {
            world.getBlockAt(x, y, z).setType(Material.SPRUCE_FENCE, false);
        }
        world.getBlockAt(x, floorY + 5, z).setType(Material.LANTERN, false);
        world.getBlockAt(x - 1, floorY + 1, z).setType(Material.MOSSY_COBBLESTONE, false);
        world.getBlockAt(x + 1, floorY + 1, z).setType(Material.MOSSY_COBBLESTONE, false);
    }

    private void buildPathToField(World world, int floorY) {
        for (int x = 9; x <= 31; x++) {
            world.getBlockAt(x, floorY, 0).setType(Material.DIRT_PATH, false);
            world.getBlockAt(x, floorY, -1).setType(Material.COARSE_DIRT, false);
            world.getBlockAt(x, floorY, 1).setType(Material.COARSE_DIRT, false);
            world.getBlockAt(x, floorY, -2).setType(Material.GRAVEL, false);
            world.getBlockAt(x, floorY, 2).setType(Material.GRAVEL, false);
        }
        buildLampPost(world, 12, -3, floorY);
        buildLampPost(world, 20, 3, floorY);
        buildLampPost(world, 28, -3, floorY);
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
        villager.customName(Component.text(role.equals(SHOP) ? "Farmer's Shop" : "Crop Buyer",
                role.equals(SHOP) ? NamedTextColor.GREEN : NamedTextColor.GOLD));
        villager.setCustomNameVisible(true);
        villager.getPersistentDataContainer().set(plugin.npcRoleKey(), PersistentDataType.STRING, role);
        villager.getPersistentDataContainer().set(plugin.npcOwnerKey(), PersistentDataType.STRING, owner.toString());
    }

    public void openInteraction(Entity entity, Player player) {
        if (!(entity instanceof Villager villager)) return;
        String owner = villager.getPersistentDataContainer().get(plugin.npcOwnerKey(), PersistentDataType.STRING);
        if (!player.getUniqueId().toString().equals(owner)) return;
        String role = villager.getPersistentDataContainer().get(plugin.npcRoleKey(), PersistentDataType.STRING);
        if (SHOP.equals(role)) plugin.guis().openShop(player);
        else if (SELL.equals(role)) plugin.guis().openSell(player);
    }
}
