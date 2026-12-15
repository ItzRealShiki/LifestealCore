package de.itzrealshiki.farm.listener;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

public final class FarmListener implements Listener {
    private final FarmSimulatorPlugin plugin;

    public FarmListener(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        boolean firstVisit = !profile.isPersonalWorldInitialized();

        try {
            World world = plugin.farmWorlds().getOrCreate(profile);
            plugin.plots().ensurePlot(profile, world);
            plugin.stalls().setup(world, player.getUniqueId());
            giveStarterHoeIfNeeded(player, profile);
            plugin.farmers().save();

            if (firstVisit || !player.getWorld().equals(world)) {
                player.teleport(plugin.plots().getPlotSpawn(profile, world));
            }

            if (!profile.hasTutorialSeen()
                    && plugin.getConfig().getBoolean("tutorial.auto-open-on-first-join", true)) {
                profile.setTutorialSeen(true);
                plugin.farmers().save();
                BukkitTaskLater.openTutorial(plugin, player);
            }
        } catch (RuntimeException exception) {
            plugin.diagnostics().error("Could not initialize personal farm for " + player.getUniqueId(), exception);
            player.sendMessage(Component.text("Your farm could not be loaded. Please contact an administrator.", NamedTextColor.RED));
        }
    }

    private void giveStarterHoeIfNeeded(Player player, FarmerProfile profile) {
        boolean alreadyHasHoe = false;
        for (ItemStack item : player.getInventory().getContents()) {
            if (plugin.items().isCustom(item, "starter_wooden_hoe")) {
                alreadyHasHoe = true;
                break;
            }
        }

        if (!alreadyHasHoe && !profile.hasStarterHoeReceived()) {
            giveOrDrop(player, plugin.items().createStarterHoe());
        }
        profile.setStarterHoeReceived(true);
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        ItemStack held = event.getItem();
        if (clicked == null || held == null) return;

        String customId = plugin.items().getCustomId(held);
        boolean hoe = "starter_wooden_hoe".equals(customId);
        Material cropType = cropBlockFor(held, customId);
        if (!hoe && cropType == null) return;

        event.setCancelled(true);
        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        World world = player.getWorld();
        if (!plugin.farmWorlds().isPlayersWorld(profile, world) || !clicked.getWorld().equals(world)) {
            player.sendMessage(Component.text("This is not your farm.", NamedTextColor.RED));
            return;
        }

        if (!plugin.plots().isInsidePlot(profile, clicked.getLocation(), world)) {
            player.sendMessage(Component.text("You can only work on your own field.", NamedTextColor.RED));
            return;
        }

        if (hoe) {
            tillOneBlock(player, profile, clicked, world);
        } else {
            plantCrop(player, clicked, held, cropType);
        }
    }

    private Material cropBlockFor(ItemStack held, String customId) {
        if ("white_seed".equals(customId)) return Material.WHEAT;

        return switch (held.getType()) {
            case POTATO -> Material.POTATOES;
            case CARROT -> Material.CARROTS;
            case BEETROOT_SEEDS -> Material.BEETROOTS;
            default -> null;
        };
    }

    private void tillOneBlock(Player player, FarmerProfile profile, Block block, World world) {
        if (block.getType() != Material.DIRT) {
            player.sendMessage(Component.text(
                    block.getType() == Material.FARMLAND ? "Already prepared." : "Use the hoe on Dirt.",
                    NamedTextColor.YELLOW));
            return;
        }

        block.setType(Material.FARMLAND, false);
        BlockData data = block.getBlockData();
        if (data instanceof org.bukkit.block.data.type.Farmland farmland) {
            farmland.setMoisture(farmland.getMaximumMoisture());
            block.setBlockData(farmland, false);
        }

        int tilled = plugin.plots().countFarmland(profile, world);
        player.sendActionBar(Component.text(tilled + "/25", NamedTextColor.GREEN));
        if (tilled >= 25 && !profile.isLandPrepared()) {
            profile.setLandPrepared(true);
            plugin.farmers().save();
            player.sendMessage(Component.text("Field ready. Visit your shop for White Seeds.", NamedTextColor.GREEN));
        }
    }

    private void plantCrop(Player player, Block farmland, ItemStack held, Material cropType) {
        if (farmland.getType() != Material.FARMLAND) {
            player.sendMessage(Component.text("Plant on prepared Farmland.", NamedTextColor.YELLOW));
            return;
        }

        Block cropBlock = farmland.getRelative(0, 1, 0);
        if (!cropBlock.getType().isAir()) {
            player.sendMessage(Component.text("This spot is occupied.", NamedTextColor.RED));
            return;
        }

        cropBlock.setType(cropType, false);
        plugin.cropGrowth().startGrowth(cropBlock);

        if (player.getGameMode() != GameMode.CREATIVE) {
            if (held.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
            else held.setAmount(held.getAmount() - 1);
        }

        int seconds = plugin.getConfig().getInt(
                "growth.times-seconds." + cropType.name(), defaultGrowthTime(cropType));
        player.sendActionBar(Component.text(cropName(cropType) + " planted • " + seconds + "s", NamedTextColor.GREEN));
    }

    private int defaultGrowthTime(Material cropType) {
        return switch (cropType) {
            case WHEAT -> 12;
            case CARROTS -> 24;
            case BEETROOTS -> 30;
            case POTATOES -> 40;
            default -> 30;
        };
    }

    private String cropName(Material cropType) {
        return switch (cropType) {
            case WHEAT -> "Wheat";
            case CARROTS -> "Carrots";
            case POTATOES -> "Potatoes";
            case BEETROOTS -> "Beetroot";
            default -> cropType.name();
        };
    }

    @EventHandler
    public void onCropBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        if (!plugin.farmWorlds().isFarmWorld(block.getWorld())) return;

        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        if (!plugin.farmWorlds().isPlayersWorld(profile, block.getWorld())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("This is not your farm.", NamedTextColor.RED));
            return;
        }

        Material cropType = block.getType();
        if (!isCrop(cropType)) {
            event.setCancelled(true);
            return;
        }

        if (!plugin.plots().isInsidePlot(profile, block.getLocation().subtract(0, 1, 0), block.getWorld())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Harvest crops on your own field.", NamedTextColor.RED));
            return;
        }

        BlockData data = block.getBlockData();
        if (!(data instanceof Ageable crop) || crop.getAge() < crop.getMaximumAge()) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Not ready yet. Wait for it to grow.", NamedTextColor.YELLOW));
            return;
        }

        event.setCancelled(true);
        plugin.cropGrowth().remove(block);
        block.setType(Material.AIR, false);
        harvest(player, cropType);
    }

    private boolean isCrop(Material material) {
        return material == Material.WHEAT || material == Material.CARROTS
                || material == Material.POTATOES || material == Material.BEETROOTS;
    }

    private void harvest(Player player, Material cropType) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        switch (cropType) {
            case WHEAT -> {
                int wheat = random.nextInt(1, 4);
                int seeds = random.nextInt(1, 3);
                giveOrDrop(player, new ItemStack(Material.WHEAT, wheat));
                giveOrDrop(player, plugin.items().createWhiteSeeds(seeds));
                player.sendActionBar(Component.text("+" + wheat + " Wheat  +" + seeds + " Seeds", NamedTextColor.GREEN));
            }
            case POTATOES -> {
                int amount = random.nextInt(2, 5);
                giveOrDrop(player, new ItemStack(Material.POTATO, amount));
                player.sendActionBar(Component.text("+" + amount + " Potatoes", NamedTextColor.GREEN));
            }
            case CARROTS -> {
                int amount = random.nextInt(1, 4);
                giveOrDrop(player, new ItemStack(Material.CARROT, amount));
                player.sendActionBar(Component.text("+" + amount + " Carrots", NamedTextColor.GREEN));
            }
            case BEETROOTS -> {
                int amount = random.nextInt(1, 4);
                int seeds = random.nextInt(1, 3);
                giveOrDrop(player, new ItemStack(Material.BEETROOT, amount));
                giveOrDrop(player, new ItemStack(Material.BEETROOT_SEEDS, seeds));
                player.sendActionBar(Component.text("+" + amount + " Beetroot  +" + seeds + " Seeds", NamedTextColor.GREEN));
            }
            default -> { }
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (plugin.farmWorlds().isFarmWorld(event.getBlockPlaced().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onNpcInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!plugin.farmWorlds().isFarmWorld(event.getRightClicked().getWorld())) return;
        if (!event.getRightClicked().getPersistentDataContainer().has(plugin.npcRoleKey())) return;
        event.setCancelled(true);
        plugin.stalls().openInteraction(event.getRightClicked(), event.getPlayer());
    }

    @EventHandler
    public void onNpcDamage(EntityDamageEvent event) {
        if (event.getEntity().getPersistentDataContainer().has(plugin.npcRoleKey())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.farmers().save();
        plugin.farmWorlds().unloadWhenEmpty(plugin.farmWorlds().getLoaded(event.getPlayer().getUniqueId()));
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        player.getInventory().addItem(stack).values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }

    private static final class BukkitTaskLater {
        private static void openTutorial(FarmSimulatorPlugin plugin, Player player) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) plugin.guis().openTutorial(player);
            }, 20L);
        }
    }
}
