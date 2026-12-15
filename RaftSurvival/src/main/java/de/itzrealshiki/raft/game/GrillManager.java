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

public final class GrillManager {
    private final RaftSurvivalPlugin plugin;
    private final NamespacedKey stationKey;
    private final NamespacedKey processingKey;

    public GrillManager(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
        this.stationKey = new NamespacedKey(plugin, "raft_station");
        this.processingKey = new NamespacedKey(plugin, "grill_processing");
    }

    public void markStation(Block block) {
        if (!(block.getState() instanceof TileState tile)) return;
        tile.getPersistentDataContainer().set(stationKey, PersistentDataType.STRING, "grill");
        tile.getPersistentDataContainer().set(processingKey, PersistentDataType.LONG, 0L);
        tile.update(true, false);
    }

    public boolean isStation(Block block) {
        if (!(block.getState() instanceof TileState tile)) return false;
        return "grill".equals(tile.getPersistentDataContainer().get(stationKey, PersistentDataType.STRING));
    }

    public void startCooking(Player player, Block block) {
        if (!isStation(block)) return;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!"fish".equals(plugin.items().customId(hand))) {
            player.sendMessage(Component.text("Halte einen deiner selbst gefangenen Fische in der Hand.", NamedTextColor.YELLOW));
            return;
        }
        if (!hasDriftwood(player)) {
            player.sendMessage(Component.text("Zum Grillen benötigst du 1x Treibholz als Brennstoff.", NamedTextColor.RED));
            return;
        }

        TileState tile = (TileState) block.getState();
        if (tile.getPersistentDataContainer().getOrDefault(processingKey, PersistentDataType.LONG, 0L) > System.currentTimeMillis()) {
            player.sendMessage(Component.text("Der Grill ist noch belegt.", NamedTextColor.GRAY));
            return;
        }

        if (hand.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
        else hand.setAmount(hand.getAmount() - 1);
        removeDriftwood(player);
        tile.getPersistentDataContainer().set(processingKey, PersistentDataType.LONG, System.currentTimeMillis() + 4000L);
        tile.update(true, false);

        Location stationLocation = block.getLocation();
        Location outputLocation = stationLocation.clone().add(0.5, 1.0, 0.5);
        player.sendMessage(Component.text("Dein Fisch wird gegrillt ... (4 Sekunden)", NamedTextColor.AQUA));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Block current = stationLocation.getBlock();
            if (current.getType() == Material.SMOKER && current.getState() instanceof TileState currentTile) {
                currentTile.getPersistentDataContainer().set(processingKey, PersistentDataType.LONG, 0L);
                currentTile.update(true, false);
            }
            ItemStack food = plugin.items().createCookedFish(1);
            Player online = Bukkit.getPlayer(player.getUniqueId());
            if (online != null) {
                online.getInventory().addItem(food).values().forEach(leftover ->
                        online.getWorld().dropItemNaturally(online.getLocation(), leftover));
                online.sendMessage(Component.text("Fertig! Du hast gegrillten Fisch erhalten.", NamedTextColor.GREEN));
            } else {
                outputLocation.getWorld().dropItemNaturally(outputLocation, food);
            }
        }, 80L);
    }

    private boolean hasDriftwood(Player player) {
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if ("driftwood".equals(plugin.items().customId(stack))) return true;
        }
        return false;
    }

    private void removeDriftwood(Player player) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            if (!"driftwood".equals(plugin.items().customId(stack))) continue;
            if (stack.getAmount() <= 1) contents[i] = null;
            else stack.setAmount(stack.getAmount() - 1);
            player.getInventory().setStorageContents(contents);
            return;
        }
    }
}
