package de.itzrealshiki.raft.game;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class WaterPurifierManager {
    private final RaftSurvivalPlugin plugin;
    private final NamespacedKey stationKey;
    private final NamespacedKey processingKey;

    public WaterPurifierManager(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
        this.stationKey = new NamespacedKey(plugin, "raft_station");
        this.processingKey = new NamespacedKey(plugin, "purifier_processing");
    }

    public void markStation(Block block) {
        if (!(block.getState() instanceof TileState tile)) return;
        tile.getPersistentDataContainer().set(stationKey, PersistentDataType.STRING, "water_purifier");
        tile.getPersistentDataContainer().set(processingKey, PersistentDataType.LONG, 0L);
        tile.update(true, false);
    }

    public boolean isStation(Block block) {
        if (!(block.getState() instanceof TileState tile)) return false;
        return "water_purifier".equals(tile.getPersistentDataContainer().get(stationKey, PersistentDataType.STRING));
    }

    public void startPurification(Player player, Block block) {
        if (!isStation(block)) return;
        if (!plugin.items().isCustom(player.getInventory().getItemInMainHand(), "salt_water")) {
            player.sendMessage(Component.text("Halte eine Flasche Salzwasser in der Hand.", NamedTextColor.YELLOW));
            return;
        }
        if (!hasResource(player, "driftwood", 1)) {
            player.sendMessage(Component.text("Zum Erhitzen benötigst du 1x Treibholz.", NamedTextColor.RED));
            return;
        }

        TileState tile = (TileState) block.getState();
        if (tile.getPersistentDataContainer().getOrDefault(processingKey, PersistentDataType.LONG, 0L) > System.currentTimeMillis()) {
            player.sendMessage(Component.text("Der Wasserfilter arbeitet bereits.", NamedTextColor.GRAY));
            return;
        }

        takeMainHand(player);
        removeResource(player, "driftwood");
        tile.getPersistentDataContainer().set(processingKey, PersistentDataType.LONG, System.currentTimeMillis() + 5000L);
        tile.update(true, false);

        Location stationLocation = block.getLocation();
        Location outputLocation = stationLocation.clone().add(0.5, 1.0, 0.5);
        player.sendMessage(Component.text("Salzwasser wird gereinigt ... (5 Sekunden)", NamedTextColor.AQUA));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Block current = stationLocation.getBlock();
            if (current.getType() == Material.BLAST_FURNACE && current.getState() instanceof TileState currentTile) {
                currentTile.getPersistentDataContainer().set(processingKey, PersistentDataType.LONG, 0L);
                currentTile.update(true, false);
            }
            ItemStack freshWater = plugin.items().createFreshWater(1);
            Player online = Bukkit.getPlayer(player.getUniqueId());
            if (online != null) {
                online.getInventory().addItem(freshWater).values().forEach(leftover ->
                        online.getWorld().dropItemNaturally(online.getLocation(), leftover));
                online.sendMessage(Component.text("Das Wasser ist jetzt trinkbar!", NamedTextColor.GREEN));
            } else {
                outputLocation.getWorld().dropItemNaturally(outputLocation, freshWater);
            }
        }, 100L);
    }

    private boolean hasResource(Player player, String id, int amount) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (id.equals(plugin.items().customId(stack))) total += stack.getAmount();
        }
        return total >= amount;
    }

    private void removeResource(Player player, String id) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            if (id.equals(plugin.items().customId(stack))) {
                if (stack.getAmount() <= 1) contents[i] = null;
                else stack.setAmount(stack.getAmount() - 1);
                player.getInventory().setStorageContents(contents);
                return;
            }
        }
    }

    private void takeMainHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
        else hand.setAmount(hand.getAmount() - 1);
    }
}
