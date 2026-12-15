package de.itzrealshiki.raft.game;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import de.itzrealshiki.raft.data.PlayerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class DriftNetManager {

    private final RaftSurvivalPlugin plugin;
    private final NamespacedKey salvageKey;
    private final NamespacedKey ownerKey;
    private final Map<UUID, Long> lastUse = new HashMap<>();

    public DriftNetManager(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
        this.salvageKey = new NamespacedKey(plugin, "floating_salvage");
        this.ownerKey = new NamespacedKey(plugin, "salvage_owner");
    }

    public void tick(long elapsedSeconds) {
        if (!plugin.getConfig().getBoolean("salvage.enabled", true)) {
            return;
        }

        int interval = Math.max(10, plugin.getConfig().getInt("salvage.spawn-interval-seconds", 35));
        if (elapsedSeconds % interval != 0) {
            return;
        }

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.getWorld().equals(plugin.oceanWorld())) {
                spawnFor(player);
            }
        }
    }

    private void spawnFor(Player player) {
        PlayerProfile profile = plugin.profiles().getOrCreate(player.getUniqueId());
        if (!profile.hasStarted()) {
            return;
        }

        Location raftCenter = new Location(
                plugin.oceanWorld(),
                profile.getOriginX() + 0.5,
                plugin.seaLevel() + 1.0,
                profile.getOriginZ() + 0.5
        );

        int maximum = Math.max(1, plugin.getConfig().getInt("salvage.maximum-per-player", 5));
        long existing = plugin.oceanWorld().getNearbyEntities(raftCenter, 26, 8, 26).stream()
                .filter(entity -> entity instanceof Item item && isOwnedSalvage(item, player.getUniqueId()))
                .count();
        if (existing >= maximum) {
            return;
        }

        int minimumRadius = Math.max(4, plugin.getConfig().getInt("salvage.minimum-radius", 8));
        int maximumRadius = Math.max(minimumRadius, plugin.getConfig().getInt("salvage.maximum-radius", 19));

        for (int attempt = 0; attempt < 8; attempt++) {
            int radius = ThreadLocalRandom.current().nextInt(minimumRadius, maximumRadius + 1);
            double angle = ThreadLocalRandom.current().nextDouble(0.0, Math.PI * 2.0);
            int x = profile.getOriginX() + (int) Math.round(Math.cos(angle) * radius);
            int z = profile.getOriginZ() + (int) Math.round(Math.sin(angle) * radius);

            if (!plugin.oceanWorld().getBlockAt(x, plugin.seaLevel(), z).isLiquid()
                    || !plugin.oceanWorld().getBlockAt(x, plugin.seaLevel() + 1, z).isEmpty()) {
                continue;
            }

            Location location = new Location(plugin.oceanWorld(), x + 0.5, plugin.seaLevel() + 1.05, z + 0.5);
            Item item = plugin.oceanWorld().dropItem(location, plugin.items().randomDebris());
            item.setGravity(false);
            item.setPickupDelay(Integer.MAX_VALUE);
            item.setVelocity(new Vector(
                    ThreadLocalRandom.current().nextDouble(-0.018, 0.018),
                    0.0,
                    ThreadLocalRandom.current().nextDouble(-0.018, 0.018)
            ));
            item.getPersistentDataContainer().set(salvageKey, PersistentDataType.BYTE, (byte) 1);
            item.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
            return;
        }
    }

    public boolean isSalvage(Item item) {
        return item.getPersistentDataContainer().has(salvageKey, PersistentDataType.BYTE);
    }

    private boolean isOwnedSalvage(Item item, UUID owner) {
        if (!isSalvage(item)) {
            return false;
        }
        String storedOwner = item.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        return owner.toString().equals(storedOwner);
    }

    public int collectNearby(Player player) {
        long now = System.currentTimeMillis();
        long cooldownMillis = Math.max(0, plugin.getConfig().getLong("salvage.net-cooldown-seconds", 2)) * 1000L;
        long nextUse = lastUse.getOrDefault(player.getUniqueId(), 0L) + cooldownMillis;
        if (now < nextUse) {
            player.sendMessage(Component.text("Dein Netz ist noch nicht bereit.", NamedTextColor.GRAY));
            return 0;
        }

        int radius = Math.max(3, plugin.getConfig().getInt("salvage.collect-radius", 14));
        int collected = 0;

        for (var entity : player.getWorld().getNearbyEntities(player.getLocation(), radius, 6, radius)) {
            if (!(entity instanceof Item item) || !isOwnedSalvage(item, player.getUniqueId())) {
                continue;
            }

            var leftovers = player.getInventory().addItem(item.getItemStack().clone());
            if (leftovers.isEmpty()) {
                item.remove();
                collected++;
            } else {
                item.setItemStack(leftovers.values().iterator().next());
                player.sendMessage(Component.text("Dein Inventar ist voll. Das Treibgut bleibt im Wasser.", NamedTextColor.RED));
                break;
            }
        }

        if (collected > 0) {
            lastUse.put(player.getUniqueId(), now);
            player.sendMessage(Component.text("Du hast " + collected + " Treibgut-Paket(e) eingesammelt!", NamedTextColor.AQUA));
        } else {
            player.sendMessage(Component.text("Kein Treibgut in Reichweite. Halte Ausschau nach schwimmenden Paketen.", NamedTextColor.GRAY));
        }
        return collected;
    }
}
