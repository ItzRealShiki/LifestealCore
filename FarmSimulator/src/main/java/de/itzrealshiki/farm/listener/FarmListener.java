package de.itzrealshiki.farm.listener;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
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
        boolean firstVisit = !profile.hasPlotCreated();

        plugin.plots().ensurePlot(profile);
        giveStarterHoeIfNeeded(player, profile);
        plugin.farmers().save();

        if (firstVisit) {
            player.teleport(plugin.plots().getPlotSpawn(profile));
            player.sendMessage(Component.text(
                    "Welcome to your farm! You have a 5x5 Dirt field and 100 Coins to get started.",
                    NamedTextColor.GREEN));
        }

        if (!profile.hasTutorialSeen()
                && plugin.getConfig().getBoolean("tutorial.auto-open-on-first-join", true)) {
            profile.setTutorialSeen(true);
            plugin.farmers().save();
            BukkitTaskLater.openTutorial(plugin, player);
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
            player.sendMessage(Component.text(
                    "You received an unbreakable Wooden Hoe. Right-click Dirt to till one block.",
                    NamedTextColor.YELLOW));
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
        if (!"starter_wooden_hoe".equals(customId) && !"white_seed".equals(customId)) return;

        event.setCancelled(true);
        if (!player.getWorld().equals(plugin.farmWorld())) {
            player.sendMessage(Component.text("Use your farming tools in the Farm World.", NamedTextColor.RED));
            return;
        }

        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        if (!plugin.plots().isInsidePlot(profile, clicked.getLocation())) {
            player.sendMessage(Component.text("You can only work on your own 5x5 farm plot.", NamedTextColor.RED));
            return;
        }

        if ("starter_wooden_hoe".equals(customId)) {
            tillOneBlock(player, profile, clicked);
        } else {
            plantWhiteSeed(player, clicked, held);
        }
    }

    private void tillOneBlock(Player player, FarmerProfile profile, Block block) {
        if (block.getType() != Material.DIRT) {
            player.sendMessage(Component.text(
                    block.getType() == Material.FARMLAND
                            ? "This block is already Farmland."
                            : "The Wooden Hoe can only till Dirt in your field.",
                    NamedTextColor.YELLOW));
            return;
        }

        block.setType(Material.FARMLAND, false);
        BlockData data = block.getBlockData();
        if (data instanceof org.bukkit.block.data.type.Farmland farmland) {
            farmland.setMoisture(farmland.getMaximumMoisture());
            block.setBlockData(farmland, false);
        }

        int tilled = plugin.plots().countFarmland(profile);
        player.sendActionBar(Component.text("Field prepared: " + tilled + "/25", NamedTextColor.GREEN));
        if (tilled >= 25 && !profile.isLandPrepared()) {
            profile.setLandPrepared(true);
            plugin.farmers().save();
            player.sendMessage(Component.text(
                    "Field ready! Visit the Farmer's Shop for White Seeds.",
                    NamedTextColor.GOLD));
            player.sendMessage(Component.text(
                    "Great! All 25 blocks are now Farmland. Visit the Farmer's Shop NPC to buy White Seeds.",
                    NamedTextColor.GREEN));
        }
    }

    private void plantWhiteSeed(Player player, Block farmland, ItemStack held) {
        if (farmland.getType() != Material.FARMLAND) {
            player.sendMessage(Component.text("White Seeds can only be planted on Farmland.", NamedTextColor.YELLOW));
            return;
        }
        Block cropBlock = farmland.getRelative(0, 1, 0);
        if (!cropBlock.getType().isAir()) {
            player.sendMessage(Component.text("There is already something above this Farmland.", NamedTextColor.RED));
            return;
        }

        cropBlock.setType(Material.WHEAT, false);
        BlockData data = cropBlock.getBlockData();
        if (data instanceof Ageable crop) {
            crop.setAge(0);
            cropBlock.setBlockData(crop, false);
        }

        if (player.getGameMode() != org.bukkit.GameMode.CREATIVE) {
            if (held.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
            else held.setAmount(held.getAmount() - 1);
        }
        player.sendMessage(Component.text("White Seed planted! Let your Wheat grow.", NamedTextColor.GREEN));
    }

    @EventHandler
    public void onCropBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        if (!block.getWorld().equals(plugin.farmWorld())) return;

        if (block.getType() != Material.WHEAT) {
            event.setCancelled(true);
            return;
        }

        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        // Wheat occupies the block above its Farmland. Check the soil position
        // so the crop belongs to the same 5x5 plot column.
        if (!plugin.plots().isInsidePlot(profile, block.getLocation().subtract(0, 1, 0))) {
            event.setCancelled(true);
            player.sendMessage(Component.text("You can only harvest crops on your own farm plot.", NamedTextColor.RED));
            return;
        }

        BlockData data = block.getBlockData();
        if (!(data instanceof Ageable crop) || crop.getAge() < crop.getMaximumAge()) {
            event.setCancelled(true);
            player.sendMessage(Component.text("This Wheat is not ready to harvest yet.", NamedTextColor.YELLOW));
            return;
        }

        event.setCancelled(true);
        block.setType(Material.AIR, false);
        int wheatAmount = ThreadLocalRandom.current().nextInt(1, 4);
        int seedAmount = ThreadLocalRandom.current().nextInt(1, 3);
        giveOrDrop(player, new ItemStack(Material.WHEAT, wheatAmount));
        giveOrDrop(player, plugin.items().createWhiteSeeds(seedAmount));
        player.sendMessage(Component.text(
                "Harvested " + wheatAmount + " Wheat and " + seedAmount + " White Seeds!",
                NamedTextColor.GREEN));
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getWorld().equals(plugin.farmWorld())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text(
                    "Building on the farming plots is not enabled yet.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onNpcInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!event.getRightClicked().getWorld().equals(plugin.farmWorld())) return;
        plugin.stalls().openInteraction(event.getRightClicked(), event.getPlayer());
        if (event.getRightClicked().getPersistentDataContainer().has(plugin.npcRoleKey())) {
            event.setCancelled(true);
        }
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
