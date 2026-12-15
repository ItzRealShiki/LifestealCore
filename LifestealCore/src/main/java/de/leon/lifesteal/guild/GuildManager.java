package de.leon.lifesteal.guild;

import de.leon.lifesteal.LifestealCore;
import de.leon.lifesteal.dungeon.DungeonManager;
import de.leon.lifesteal.economy.Currency;
import de.leon.lifesteal.economy.EconomyManager;
import de.leon.lifesteal.util.Msg;
import de.leon.lifesteal.util.Num;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class GuildManager {
    public static final class Guild {
        private final String id;
        private String name;
        private final UUID leader;
        private final LinkedHashMap<UUID, Member> members = new LinkedHashMap<>();
        private double money;
        private double rubies;
        private int level = 1;
        private int experience;

        Guild(String id, String name, UUID leader) {
            this.id = id; this.name = name; this.leader = leader;
        }
        public String id() { return id; }
        public String name() { return name; }
        public UUID leader() { return leader; }
        public Set<UUID> memberIds() { return Collections.unmodifiableSet(members.keySet()); }
        public int memberCount() { return members.size(); }
        public int level() { return level; }
        public int experience() { return experience; }
        public double bankMoney() { return money; }
        public double bankRubies() { return rubies; }
        public boolean contains(UUID id) { return members.containsKey(id); }
        public String role(UUID id) { Member member = members.get(id); return member == null ? null : member.role; }
    }

    private static final class Member {
        String name;
        String role;
        Member(String name, String role) { this.name = name; this.role = role; }
    }
    private record Invite(String guildId, long expiresAt) {}

    private final LifestealCore plugin;
    private final EconomyManager economy;
    private final File file;
    private final Map<String, Guild> guilds = new LinkedHashMap<>();
    private final Map<UUID, String> membership = new HashMap<>();
    private final Map<UUID, Invite> invitations = new ConcurrentHashMap<>();

    public GuildManager(LifestealCore plugin, EconomyManager economy) {
        this.plugin = plugin;
        this.economy = economy;
        this.file = new File(plugin.getDataFolder(), "guilds.yml");
        load();
    }

    public Collection<Guild> allGuilds() { return Collections.unmodifiableCollection(guilds.values()); }
    public Guild guildOf(UUID player) { String id = membership.get(player); return id == null ? null : guilds.get(id); }
    public Guild byName(String name) {
        if (name == null) return null;
        return guilds.values().stream().filter(g -> g.name.equalsIgnoreCase(name)).findFirst().orElse(null);
    }
    public boolean isLeader(Guild guild, UUID player) { return guild != null && guild.leader.equals(player); }
    public boolean canManage(Guild guild, UUID player) {
        if (guild == null) return false;
        String role = guild.role(player);
        return "LEADER".equals(role) || "OFFICER".equals(role);
    }

    private void load() {
        guilds.clear(); membership.clear();
        if (!file.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("guilds");
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) continue;
            try {
                UUID leader = UUID.fromString(section.getString("leader", ""));
                Guild guild = new Guild(id, section.getString("name", "Guild"), leader);
                guild.money = Math.max(0, section.getDouble("bank.money", 0));
                guild.rubies = Math.max(0, section.getDouble("bank.rubies", 0));
                guild.level = Math.max(1, section.getInt("level", 1));
                guild.experience = Math.max(0, section.getInt("experience", 0));
                ConfigurationSection members = section.getConfigurationSection("members");
                if (members != null) for (String memberKey : members.getKeys(false)) {
                    try {
                        UUID memberId = UUID.fromString(memberKey);
                        String role = members.getString(memberKey + ".role", "MEMBER").toUpperCase(Locale.ROOT);
                        if (!Set.of("LEADER", "OFFICER", "MEMBER").contains(role)) role = "MEMBER";
                        guild.members.put(memberId, new Member(members.getString(memberKey + ".name", memberKey), role));
                        membership.put(memberId, id);
                    } catch (IllegalArgumentException ignored) { }
                }
                guild.members.putIfAbsent(leader, new Member(section.getString("leader-name", "Leader"), "LEADER"));
                guilds.put(id, guild);
                membership.put(leader, id);
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Skipped invalid guild entry in guilds.yml: " + id);
            }
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Guild guild : guilds.values()) {
            String root = "guilds." + guild.id;
            yaml.set(root + ".name", guild.name);
            yaml.set(root + ".leader", guild.leader.toString());
            yaml.set(root + ".bank.money", guild.money);
            yaml.set(root + ".bank.rubies", guild.rubies);
            yaml.set(root + ".level", guild.level);
            yaml.set(root + ".experience", guild.experience);
            for (Map.Entry<UUID, Member> e : guild.members.entrySet()) {
                yaml.set(root + ".members." + e.getKey() + ".name", e.getValue().name);
                yaml.set(root + ".members." + e.getKey() + ".role", e.getValue().role);
            }
        }
        try {
            File temp = new File(file.getParentFile(), "guilds.yml.tmp");
            yaml.save(temp);
            try {
                java.nio.file.Files.move(temp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                java.nio.file.Files.move(temp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save guild data: " + e.getMessage());
        }
    }

    private boolean create(Player player, String name) {
        if (guildOf(player.getUniqueId()) != null) { Msg.err(player, "You are already in a guild"); return false; }
        if (!name.matches("[A-Za-z0-9_]{3,16}") || byName(name) != null) {
            Msg.err(player, "Guild name must be unique and contain 3-16 letters, numbers or underscores"); return false;
        }
        double cost = Math.max(0, plugin.getConfig().getDouble("guilds.create-cost", 5000));
        if (cost > 0 && !economy.withdraw(player.getUniqueId(), Currency.MONEY, cost, "GUILD_CREATE", name)) {
            Msg.err(player, "Creating a guild costs {cost} Money", "cost", Num.format(cost)); return false;
        }
        Guild guild = new Guild(UUID.randomUUID().toString(), name, player.getUniqueId());
        guild.members.put(player.getUniqueId(), new Member(player.getName(), "LEADER"));
        guilds.put(guild.id, guild); membership.put(player.getUniqueId(), guild.id);
        save(); Msg.ok(player, "Guild {guild} created", "guild", name); return true;
    }

    private void invite(Player actor, Player target) {
        Guild guild = guildOf(actor.getUniqueId());
        if (!canManage(guild, actor.getUniqueId())) { Msg.err(actor, "Only guild leaders and officers can invite players"); return; }
        if (guildOf(target.getUniqueId()) != null) { Msg.err(actor, "That player is already in a guild"); return; }
        if (guild.memberCount() >= maxMembers(guild)) { Msg.err(actor, "Your guild is full"); return; }
        invitations.put(target.getUniqueId(), new Invite(guild.id, System.currentTimeMillis() + 300_000));
        Msg.ok(actor, "Invitation sent to {player}", "player", target.getName());
        Msg.info(target, "{player} invited you to {guild}. Use /guild accept or /guild deny.",
                "player", actor.getName(), "guild", guild.name);
    }

    private int maxMembers(Guild guild) {
        return Math.max(2, plugin.getConfig().getInt("guilds.max-members", 20))
                + Math.max(0, guild.level - 1) * Math.max(0, plugin.getConfig().getInt("guilds.extra-members-per-level", 1));
    }

    private void accept(Player player) {
        Invite invite = invitations.remove(player.getUniqueId());
        if (invite == null || invite.expiresAt < System.currentTimeMillis()) { Msg.err(player, "You do not have a valid guild invitation"); return; }
        if (guildOf(player.getUniqueId()) != null) { Msg.err(player, "Leave your current guild first"); return; }
        Guild guild = guilds.get(invite.guildId);
        if (guild == null || guild.memberCount() >= maxMembers(guild)) { Msg.err(player, "That guild is unavailable or full"); return; }
        guild.members.put(player.getUniqueId(), new Member(player.getName(), "MEMBER"));
        membership.put(player.getUniqueId(), guild.id);
        save();
        for (UUID id : guild.memberIds()) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) Msg.info(member, "{player} joined the guild", "player", player.getName());
        }
    }


    private void disband(Player player) {
        Guild guild = guildOf(player.getUniqueId());
        if (guild == null) {
            Msg.err(player, "You are not in a guild");
            return;
        }
        if (!isLeader(guild, player.getUniqueId())) {
            Msg.err(player, "Only the guild leader can disband the guild");
            return;
        }
        String guildName = guild.name;
        for (UUID memberId : new ArrayList<>(guild.memberIds())) {
            membership.remove(memberId);
            Player online = Bukkit.getPlayer(memberId);
            if (online != null) Msg.info(online, "Guild {guild} has been disbanded", "guild", guildName);
        }
        guilds.remove(guild.id);
        save();
    }

    private void leave(Player player) {
        Guild guild = guildOf(player.getUniqueId());
        if (guild == null) { Msg.err(player, "You are not in a guild"); return; }
        if (isLeader(guild, player.getUniqueId())) { Msg.err(player, "The leader must disband the guild or transfer leadership"); return; }
        guild.members.remove(player.getUniqueId()); membership.remove(player.getUniqueId()); save();
        Msg.info(player, "You left {guild}", "guild", guild.name);
    }

    private void kick(Player actor, String targetName) {
        Guild guild = guildOf(actor.getUniqueId());
        if (!canManage(guild, actor.getUniqueId())) { Msg.err(actor, "You cannot manage guild members"); return; }
        UUID target = findMember(guild, targetName);
        if (target == null || target.equals(guild.leader) || target.equals(actor.getUniqueId())) { Msg.err(actor, "Member cannot be removed"); return; }
        if ("OFFICER".equals(guild.role(target)) && !isLeader(guild, actor.getUniqueId())) { Msg.err(actor, "Only the leader can remove an officer"); return; }
        guild.members.remove(target); membership.remove(target); save();
        Player online = Bukkit.getPlayer(target);
        if (online != null) Msg.err(online, "You were removed from guild {guild}", "guild", guild.name);
        Msg.ok(actor, "{player} was removed", "player", targetName);
    }

    private UUID findMember(Guild guild, String name) {
        if (guild == null) return null;
        for (Map.Entry<UUID, Member> entry : guild.members.entrySet())
            if (entry.getValue().name.equalsIgnoreCase(name)) return entry.getKey();
        return null;
    }

    private void setRole(Player actor, String targetName, String role) {
        Guild guild = guildOf(actor.getUniqueId());
        if (!isLeader(guild, actor.getUniqueId())) { Msg.err(actor, "Only the guild leader can change ranks"); return; }
        UUID target = findMember(guild, targetName);
        if (target == null || target.equals(guild.leader)) { Msg.err(actor, "Member not found"); return; }
        guild.members.get(target).role = role; save();
        Msg.ok(actor, "{player} is now {role}", "player", targetName, "role", role);
    }

    public void addExperience(String guildName, int amount) {
        Guild guild = byName(guildName);
        if (guild == null || amount <= 0) return;
        guild.experience += amount;
        int threshold = Math.max(100, plugin.getConfig().getInt("guilds.xp-per-level", 100));
        while (guild.experience >= threshold) {
            guild.experience -= threshold; guild.level++;
            for (UUID id : guild.memberIds()) {
                Player online = Bukkit.getPlayer(id);
                if (online != null) Msg.ok(online, "Your guild reached level {level}", "level", guild.level);
            }
        }
        save();
    }

    public void creditDungeonReward(String guildName, double money, double rubies, int xp) {
        Guild guild = byName(guildName);
        if (guild == null) return;
        guild.money += Math.max(0, money); guild.rubies += Math.max(0, rubies);
        addExperience(guildName, xp); save();
    }

    private void bank(Player player, String[] args) {
        Guild guild = guildOf(player.getUniqueId());
        if (guild == null) { Msg.err(player, "You are not in a guild"); return; }
        if (args.length == 1) {
            Msg.info(player, "Guild bank: {money} Money | {rubies} Rubies",
                    "money", Num.format(guild.money), "rubies", Num.format(guild.rubies)); return;
        }
        if (args.length < 4) { Msg.info(player, "Usage: /guild bank <deposit|withdraw> <money|rubies> <amount>"); return; }
        String action = args[1].toLowerCase(Locale.ROOT);
        Currency currency = Currency.parse(args[2]);
        double amount = Num.parse(args[3]);
        if (!Set.of("deposit", "withdraw").contains(action) || currency == null || !(amount > 0) || !Double.isFinite(amount)) {
            Msg.err(player, "Invalid bank command"); return;
        }
        if (action.equals("deposit")) {
            if (!economy.withdraw(player.getUniqueId(), currency, amount, "GUILD_BANK_DEPOSIT", guild.name)) {
                Msg.err(player, "Not enough {currency}", "currency", currency.display()); return;
            }
            if (currency == Currency.MONEY) guild.money += amount; else guild.rubies += amount;
            save(); Msg.ok(player, "Deposited {amount} {currency}", "amount", Num.format(amount), "currency", currency.display()); return;
        }
        if (!canManage(guild, player.getUniqueId())) { Msg.err(player, "Only leaders and officers can withdraw"); return; }
        double current = currency == Currency.MONEY ? guild.money : guild.rubies;
        if (current + 1e-9 < amount) { Msg.err(player, "The guild bank does not have enough funds"); return; }
        if (currency == Currency.MONEY) guild.money -= amount; else guild.rubies -= amount;
        economy.deposit(player.getUniqueId(), currency, amount, "GUILD_BANK_WITHDRAW", guild.name);
        save(); Msg.ok(player, "Withdrew {amount} {currency}", "amount", Num.format(amount), "currency", currency.display());
    }

    private void info(CommandSender sender, Guild guild) {
        if (guild == null) { Msg.err(sender, "Guild not found"); return; }
        Msg.info(sender, "{guild} | Level {level} | Members {members}/{max}",
                "guild", guild.name, "level", guild.level, "members", guild.memberCount(), "max", maxMembers(guild));
        Msg.info(sender, "Bank: {money} Money | {rubies} Rubies | XP: {xp}",
                "money", Num.format(guild.money), "rubies", Num.format(guild.rubies), "xp", guild.experience);
        String members = guild.members.entrySet().stream()
                .map(e -> e.getValue().name + " [" + e.getValue().role + "]" + (Bukkit.getPlayer(e.getKey()) == null ? " (offline)" : ""))
                .reduce((a,b) -> a + ", " + b).orElse("None");
        Msg.info(sender, "Members: {members}", "members", members);
    }

    public TabExecutor command(DungeonManager dungeons) {
        return new TabExecutor() {
            @Override
            public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
                if (args.length == 0) { Msg.info(sender, "/guild <create|invite|accept|deny|leave|kick|promote|demote|disband|info|list|bank|dungeon>"); return true; }
                String sub = args[0].toLowerCase(Locale.ROOT);
                if (sub.equals("list")) {
                    String list = guilds.values().stream().sorted(Comparator.comparing(g -> g.name.toLowerCase(Locale.ROOT)))
                            .map(g -> g.name + " (Lv." + g.level + ", " + g.memberCount() + " members)")
                            .reduce((a,b) -> a + " | " + b).orElse("No guilds yet");
                    Msg.info(sender, "Guilds: {list}", "list", list); return true;
                }
                if (sub.equals("info")) {
                    Guild own = sender instanceof Player p ? guildOf(p.getUniqueId()) : null;
                    info(sender, args.length > 1 ? byName(args[1]) : own); return true;
                }
                if (!(sender instanceof Player player)) { Msg.err(sender, "Only players can use this command"); return true; }
                switch (sub) {
                    case "create" -> { if (args.length < 2) Msg.info(player, "Usage: /guild create <name>"); else create(player, args[1]); }
                    case "invite" -> {
                        if (args.length < 2) Msg.info(player, "Usage: /guild invite <player>");
                        else { Player target = Bukkit.getPlayerExact(args[1]); if (target == null) Msg.err(player, "Player is not online"); else invite(player, target); }
                    }
                    case "accept" -> accept(player);
                    case "deny" -> { invitations.remove(player.getUniqueId()); Msg.info(player, "Guild invitation declined"); }
                    case "leave" -> leave(player);
                    case "disband" -> disband(player);
                    case "kick" -> { if (args.length < 2) Msg.info(player, "Usage: /guild kick <player>"); else kick(player, args[1]); }
                    case "promote" -> { if (args.length < 2) Msg.info(player, "Usage: /guild promote <player>"); else setRole(player, args[1], "OFFICER"); }
                    case "demote" -> { if (args.length < 2) Msg.info(player, "Usage: /guild demote <player>"); else setRole(player, args[1], "MEMBER"); }
                    case "bank" -> bank(player, args);
                    case "dungeon" -> {
                        Guild guild = guildOf(player.getUniqueId());
                        if (!canManage(guild, player.getUniqueId())) Msg.err(player, "Only guild leaders and officers can start a guild dungeon");
                        else if (args.length < 2) Msg.info(player, "Usage: /guild dungeon <easy|normal|hard>");
                        else if (dungeons == null) Msg.err(player, "Dungeons are disabled");
                        else dungeons.startGuild(player, guild, args[1]);
                    }
                    default -> Msg.info(player, "Usage: /guild <create|invite|accept|deny|leave|kick|promote|demote|info|list|bank|dungeon>");
                }
                return true;
            }

            @Override
            public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
                if (args.length == 1) return filter(List.of("create","invite","accept","deny","leave","kick","promote","demote","disband","info","list","bank","dungeon"), args[0]);
                if (args.length == 2) {
                    if (args[0].equalsIgnoreCase("invite")) return online(args[1]);
                    if (args[0].equalsIgnoreCase("kick") || args[0].equalsIgnoreCase("promote") || args[0].equalsIgnoreCase("demote")) {
                        Guild guild = sender instanceof Player p ? guildOf(p.getUniqueId()) : null;
                        if (guild == null) return List.of();
                        return guild.members.values().stream().map(m -> m.name)
                                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
                    }
                    if (args[0].equalsIgnoreCase("dungeon")) return filter(List.of("easy","normal","hard"), args[1]);
                    if (args[0].equalsIgnoreCase("bank")) return filter(List.of("deposit","withdraw"), args[1]);
                }
                if (args.length == 3 && args[0].equalsIgnoreCase("bank")) return filter(List.of("money","rubies"), args[2]);
                if (args.length == 4 && args[0].equalsIgnoreCase("bank")) return filter(List.of("100","1k","10k"), args[3]);
                return List.of();
            }
        };
    }

    private static List<String> online(String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
    private static List<String> filter(List<String> values, String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return values.stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    public void shutdown() { save(); }
}
