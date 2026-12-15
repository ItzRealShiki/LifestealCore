package de.itzrealshiki.raft.game;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class RaftTeamManager {
    private final RaftSurvivalPlugin plugin;
    private final File file;
    private final Map<UUID, UUID> owners = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> invites = new HashMap<>();
    private YamlConfiguration data;

    public RaftTeamManager(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "teams.yml");
    }

    public void load() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create the RaftSurvival data folder.");
        }
        data = YamlConfiguration.loadConfiguration(file);
        owners.clear();
        invites.clear();

        ConfigurationSection members = data.getConfigurationSection("members");
        if (members != null) {
            for (String member : members.getKeys(false)) {
                try {
                    UUID memberId = UUID.fromString(member);
                    UUID ownerId = UUID.fromString(members.getString(member, member));
                    if (!memberId.equals(ownerId)) {
                        owners.put(memberId, ownerId);
                    }
                } catch (IllegalArgumentException exception) {
                    plugin.getLogger().warning("Ignoring invalid team member entry: " + member);
                }
            }
        }

        ConfigurationSection inviteTargets = data.getConfigurationSection("invites");
        if (inviteTargets != null) {
            for (String target : inviteTargets.getKeys(false)) {
                try {
                    UUID targetId = UUID.fromString(target);
                    ConfigurationSection targetInvites = inviteTargets.getConfigurationSection(target);
                    if (targetInvites == null) continue;
                    Map<UUID, Long> pending = new HashMap<>();
                    for (String owner : targetInvites.getKeys(false)) {
                        try {
                            pending.put(UUID.fromString(owner), targetInvites.getLong(owner));
                        } catch (IllegalArgumentException ignored) {
                            plugin.getLogger().warning("Ignoring invalid team invitation: " + owner);
                        }
                    }
                    if (!pending.isEmpty()) invites.put(targetId, pending);
                } catch (IllegalArgumentException exception) {
                    plugin.getLogger().warning("Ignoring invalid invite target: " + target);
                }
            }
        }
        purgeExpiredInvites();
    }

    public UUID ownerOf(UUID memberId) {
        return owners.getOrDefault(memberId, memberId);
    }

    public boolean isOwner(UUID playerId) {
        return ownerOf(playerId).equals(playerId);
    }

    public Set<UUID> membersOf(UUID ownerId) {
        Set<UUID> members = new HashSet<>();
        members.add(ownerId);
        owners.forEach((member, owner) -> {
            if (owner.equals(ownerId)) members.add(member);
        });
        return members;
    }

    public void invite(Player inviter, Player target) {
        UUID ownerId = ownerOf(inviter.getUniqueId());
        if (!ownerId.equals(inviter.getUniqueId())) {
            inviter.sendMessage(Component.text("Nur der Floß-Besitzer kann neue Spieler einladen.", NamedTextColor.RED));
            return;
        }
        if (target.getUniqueId().equals(ownerId) || !ownerOf(target.getUniqueId()).equals(target.getUniqueId())) {
            inviter.sendMessage(Component.text("Dieser Spieler gehört bereits zu einem anderen Floß-Team.", NamedTextColor.RED));
            return;
        }
        int maximum = Math.max(2, plugin.getConfig().getInt("multiplayer.maximum-members", 4));
        if (membersOf(ownerId).size() >= maximum) {
            inviter.sendMessage(Component.text("Dein Floß-Team ist bereits voll (" + maximum + " Spieler).", NamedTextColor.RED));
            return;
        }

        long expiry = System.currentTimeMillis()
                + Math.max(60, plugin.getConfig().getLong("multiplayer.invite-expiry-seconds", 300)) * 1000L;
        invites.computeIfAbsent(target.getUniqueId(), ignored -> new HashMap<>()).put(ownerId, expiry);
        save();
        target.sendMessage(Component.text(inviter.getName() + " hat dich auf sein Floß eingeladen. Nutze /raft accept.", NamedTextColor.AQUA));
        inviter.sendMessage(Component.text("Einladung an " + target.getName() + " gesendet.", NamedTextColor.GREEN));
    }

    public void accept(Player target, String ownerToken) {
        purgeExpiredInvites();
        Map<UUID, Long> pending = invites.get(target.getUniqueId());
        if (pending == null || pending.isEmpty()) {
            target.sendMessage(Component.text("Du hast keine offene Floß-Einladung.", NamedTextColor.RED));
            return;
        }
        if (!ownerOf(target.getUniqueId()).equals(target.getUniqueId())) {
            target.sendMessage(Component.text("Du bist bereits in einem Floß-Team. Nutze zuerst /raft leave.", NamedTextColor.RED));
            return;
        }

        List<UUID> matches = new ArrayList<>();
        for (UUID owner : pending.keySet()) {
            if (ownerToken == null || owner.toString().startsWith(ownerToken.toLowerCase())) {
                matches.add(owner);
            }
        }
        if (matches.size() != 1) {
            if (matches.isEmpty()) {
                target.sendMessage(Component.text("Keine passende Einladung gefunden.", NamedTextColor.YELLOW));
            } else {
                target.sendMessage(Component.text("Du hast mehrere Einladungen. Nutze /raft accept <Besitzer-ID>:", NamedTextColor.YELLOW));
                for (UUID owner : matches) {
                    Player ownerPlayer = Bukkit.getPlayer(owner);
                    String ownerName = ownerPlayer == null ? "Offline" : ownerPlayer.getName();
                    target.sendMessage(Component.text(ownerName + " – " + owner.toString().substring(0, 8), NamedTextColor.GRAY));
                }
            }
            return;
        }

        UUID ownerId = matches.getFirst();
        if (membersOf(ownerId).size() >= Math.max(2, plugin.getConfig().getInt("multiplayer.maximum-members", 4))) {
            target.sendMessage(Component.text("Dieses Floß-Team ist inzwischen voll.", NamedTextColor.RED));
            pending.remove(ownerId);
            save();
            return;
        }

        owners.put(target.getUniqueId(), ownerId);
        invites.remove(target.getUniqueId());
        save();
        target.sendMessage(Component.text("Du bist dem Floß-Team beigetreten! Nutze /raft start, um zum Floß zu reisen.", NamedTextColor.GREEN));
        Player owner = Bukkit.getPlayer(ownerId);
        if (owner != null) owner.sendMessage(Component.text(target.getName() + " ist deinem Floß-Team beigetreten.", NamedTextColor.AQUA));
    }

    public void leave(Player player) {
        UUID playerId = player.getUniqueId();
        UUID ownerId = ownerOf(playerId);
        if (ownerId.equals(playerId)) {
            Set<UUID> members = membersOf(ownerId);
            members.remove(ownerId);
            for (UUID member : members) {
                owners.remove(member);
                Player online = Bukkit.getPlayer(member);
                if (online != null) online.sendMessage(Component.text("Das Floß-Team wurde vom Besitzer aufgelöst. Nutze /raft start für dein eigenes Floß.", NamedTextColor.YELLOW));
            }
            player.sendMessage(Component.text("Dein Floß-Team wurde aufgelöst.", NamedTextColor.YELLOW));
        } else {
            owners.remove(playerId);
            player.sendMessage(Component.text("Du hast das Floß-Team verlassen. Nutze /raft start für dein eigenes Floß.", NamedTextColor.YELLOW));
            Player owner = Bukkit.getPlayer(ownerId);
            if (owner != null) owner.sendMessage(Component.text(player.getName() + " hat dein Floß-Team verlassen.", NamedTextColor.GRAY));
        }
        save();
    }

    public void sendInfo(Player player) {
        UUID owner = ownerOf(player.getUniqueId());
        Set<UUID> members = membersOf(owner);
        player.sendMessage(Component.text("Floß-Team (" + members.size() + "/" +
                plugin.getConfig().getInt("multiplayer.maximum-members", 4) + ")", NamedTextColor.GOLD));
        player.sendMessage(Component.text("Besitzer-ID: " + owner.toString().substring(0, 8), NamedTextColor.GRAY));
        for (UUID member : members) {
            Player online = Bukkit.getPlayer(member);
            String name = online != null ? online.getName() : Bukkit.getOfflinePlayer(member).getName();
            if (name == null) name = member.toString().substring(0, 8);
            player.sendMessage(Component.text((member.equals(owner) ? "★ " : "• ") + name
                    + (online == null ? " (offline)" : " (online)"),
                    online == null ? NamedTextColor.GRAY : NamedTextColor.AQUA));
        }
    }

    private void purgeExpiredInvites() {
        long now = System.currentTimeMillis();
        invites.values().forEach(map -> map.entrySet().removeIf(entry -> entry.getValue() < now));
        invites.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    public synchronized void save() {
        if (data == null) data = new YamlConfiguration();
        data.set("members", null);
        data.set("invites", null);
        owners.forEach((member, owner) -> data.set("members." + member, owner.toString()));
        invites.forEach((target, pending) ->
                pending.forEach((owner, expiry) -> data.set("invites." + target + "." + owner, expiry)));
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not save team data: " + exception.getMessage());
        }
    }
}
