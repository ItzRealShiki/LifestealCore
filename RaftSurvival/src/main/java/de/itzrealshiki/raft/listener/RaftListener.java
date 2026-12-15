package de.itzrealshiki.raft.listener;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import de.itzrealshiki.raft.data.PlayerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class RaftListener implements Listener {
    private static final Set<String> BUILD_PIECES = Set.of(
            "raft_plank", "raft_rail", "raft_storage", "water_purifier", "grill", "raft_lantern"
    );

    private final RaftSurvivalPlugin plugin;

    public RaftListener(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH
                || !event.getPlayer().getWorld().equals(plugin.oceanWorld())
                || !(event.getCaught() instanceof Item caught)) return;

        int debrisChance = Math.max(0, Math.min(100,
                plugin.getConfig().getInt("fishing.debris-chance-percent", 14)));
        if (ThreadLocalRandom.current().nextInt(100) < debrisChance) {
            caught.setItemStack(plugin.items().randomDebris());
            event.getPlayer().sendMessage(Component.text("Du hast Treibgut gefangen!", NamedTextColor.GRAY));
        } else {
            caught.setItemStack(plugin.fish().roll());
            event.getPlayer().sendMessage(Component.text("Guter Fang! Bring den Fisch zum Grill, um ihn zuzubereiten.", NamedTextColor.AQUA));
        }
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        String id = plugin.items().customId(event.getItem());
        Player player = event.getPlayer();
        PlayerProfile profile = plugin.profiles().getOrCreate(player.getUniqueId());

        if ("salt_water".equals(id) || "fish".equals(id)) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Das kannst du so nicht konsumieren. Salzwasser reinigen und Fisch zuerst grillen.", NamedTextColor.RED));
            return;
        }
        if ("fresh_water".equals(id)) {
            profile.setThirst(profile.getThirst() + plugin.thirstFromWater());
            plugin.profiles().save();
            player.sendMessage(Component.text("Du hast frisches Wasser getrunken. Durst: " + profile.getThirst() + "%.", NamedTextColor.AQUA));
        } else if ("cooked_fish".equals(id)) {
            profile.setHunger(profile.getHunger() + 35);
            plugin.profiles().save();
            player.sendMessage(Component.text("Lecker! Hunger: " + profile.getHunger() + "%.", NamedTextColor.GOLD));
        }
    }

    @EventHandler
    public void onBuild(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (!player.getWorld().equals(plugin.oceanWorld())) return;

        PlayerProfile profile = plugin.raftProfile(player);
        if (!profile.hasStarted() || !plugin.rafts().isBuildLocationAllowed(profile, event.getBlockPlaced().getLocation())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Du kannst nur innerhalb des Baubereichs deines Floß-Teams bauen.", NamedTextColor.RED));
            return;
        }

        String id = plugin.items().customId(event.getItemInHand());
        if (id == null || !BUILD_PIECES.contains(id)) return;
        profile.addRaftBlocks(1);

        if ("water_purifier".equals(id)) plugin.purifier().markStation(event.getBlockPlaced());
        if ("grill".equals(id)) plugin.grill().markStation(event.getBlockPlaced());
        player.sendMessage(Component.text("Floß-Bauteil platziert. Bauteile: " + profile.getRaftBlocks(), NamedTextColor.GRAY));
    }

    @EventHandler
    public void onProtectedFloorDamage(BlockDamageEvent event) {
        Block block = event.getBlock();
        if (block.getWorld().equals(plugin.oceanWorld())
                && block.getY() == plugin.oceanWorld().getMinHeight()
                && block.getType() == Material.DEEPSLATE) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block broken = event.getBlock();
        if (broken.getWorld().equals(plugin.oceanWorld())
                && broken.getY() == plugin.oceanWorld().getMinHeight()
                && broken.getType() == Material.DEEPSLATE) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Der tiefste Deepslate-Boden ist unzerstörbar.", NamedTextColor.GRAY));
            return;
        }
        if (!player.getWorld().equals(plugin.oceanWorld())) return;
        PlayerProfile profile = plugin.raftProfile(player);
        if (!profile.hasStarted() || !plugin.rafts().isBuildLocationAllowed(profile, event.getBlock().getLocation())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Dieser Bereich gehört nicht zu deinem Floß-Team.", NamedTextColor.RED));
            return;
        }
        profile.addRaftBlocks(-1);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) return;

        Player player = event.getPlayer();
        if (!player.getWorld().equals(plugin.oceanWorld())) return;

        Block clicked = event.getClickedBlock();
        ItemStack hand = event.getItem();

        if (clicked != null && plugin.purifier().isStation(clicked)) {
            event.setCancelled(true);
            plugin.purifier().startPurification(player, clicked);
            return;
        }
        if (clicked != null && plugin.grill().isStation(clicked)) {
            event.setCancelled(true);
            plugin.grill().startCooking(player, clicked);
            return;
        }

        if (clicked != null && clicked.getType() == Material.WATER
                && hand != null && hand.getType() == Material.GLASS_BOTTLE) {
            event.setCancelled(true);
            if (hand.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
            else hand.setAmount(hand.getAmount() - 1);
            giveOrDrop(player, plugin.items().createSaltWater(1));
            player.sendMessage(Component.text("Du hast eine Flasche Salzwasser gesammelt. Trink es nicht direkt!", NamedTextColor.GRAY));
            return;
        }

        if (plugin.items().isCustom(hand, "drift_net")) {
            event.setCancelled(true);
            plugin.driftNets().collectNearby(player);
        }
    }

    @EventHandler
    public void onCraftMenuClick(InventoryClickEvent event) {
        plugin.crafting().handleClick(event);
    }

    @EventHandler
    public void onCraftMenuDrag(InventoryDragEvent event) {
        plugin.crafting().handleDrag(event);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.profiles().save();
        plugin.teams().save();
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        player.getInventory().addItem(stack).values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }
}
