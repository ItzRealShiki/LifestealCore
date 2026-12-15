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
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.concurrent.ThreadLocalRandom;

public final class RaftListener implements Listener {

    private final RaftSurvivalPlugin plugin;

    public RaftListener(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }
        if (!event.getPlayer().getWorld().equals(plugin.oceanWorld())) {
            return;
        }
        if (!(event.getCaught() instanceof Item caught)) {
            return;
        }

        int debrisChance = Math.max(0, Math.min(100, plugin.getConfig().getInt("fishing.debris-chance-percent", 14)));
        if (ThreadLocalRandom.current().nextInt(100) < debrisChance) {
            caught.setItemStack(plugin.items().randomDebris());
            event.getPlayer().sendMessage(Component.text("Du hast Treibgut gefangen!", NamedTextColor.GRAY));
        } else {
            caught.setItemStack(plugin.fish().roll());
            event.getPlayer().sendMessage(Component.text("Guter Fang! Ein neuer Fisch ist in deiner Sammlung.", NamedTextColor.AQUA));
        }
    }

    @EventHandler
    public void onDrink(PlayerItemConsumeEvent event) {
        if (!plugin.items().isCustom(event.getItem(), "fresh_water")) {
            return;
        }

        PlayerProfile profile = plugin.profiles().getOrCreate(event.getPlayer().getUniqueId());
        int before = profile.getThirst();
        profile.setThirst(before + plugin.thirstFromWater());
        plugin.profiles().save();

        event.getPlayer().sendMessage(Component.text(
                "Du hast getrunken. Durst: " + profile.getThirst() + "%.",
                NamedTextColor.AQUA
        ));
    }

    @EventHandler
    public void onRaftPlankPlace(BlockPlaceEvent event) {
        if (!plugin.items().isCustom(event.getItemInHand(), "raft_plank")) {
            return;
        }

        Player player = event.getPlayer();
        if (!player.getWorld().equals(plugin.oceanWorld())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Floß-Planken kannst du nur in der Ozeanwelt verbauen.", NamedTextColor.RED));
            return;
        }

        PlayerProfile profile = plugin.profiles().getOrCreate(player.getUniqueId());
        Block block = event.getBlockPlaced();
        if (!plugin.rafts().isBuildLocationAllowed(profile, block.getLocation())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("Dieser Bauplatz liegt außerhalb deines Floß-Baubereichs.", NamedTextColor.RED));
            return;
        }

        profile.addRaftBlocks(1);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.profiles().save();
    }
}
