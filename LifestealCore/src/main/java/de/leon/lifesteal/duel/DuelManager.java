package de.leon.lifesteal.duel;

import de.leon.lifesteal.LifestealCore;
import de.leon.lifesteal.economy.EconomyManager;
import de.leon.lifesteal.guild.GuildManager;
import de.leon.lifesteal.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.*;

public final class DuelManager implements Listener {
    private static final class Snapshot {
        final Location location; final ItemStack[] contents; final ItemStack[] armor; final ItemStack offhand;
        final int level; final float exp; final int food; final float saturation; final double health;
        Snapshot(Player player) {
            location=player.getLocation().clone();contents=cloneItems(player.getInventory().getContents());
            armor=cloneItems(player.getInventory().getArmorContents());offhand=copy(player.getInventory().getItemInOffHand());
            level=player.getLevel();exp=player.getExp();food=player.getFoodLevel();saturation=player.getSaturation();health=player.getHealth();
        }
    }
    private static final class Match {
        final String id; final Set<UUID> participants=new LinkedHashSet<>(); final Set<UUID> alive=new LinkedHashSet<>();
        final Map<UUID,Snapshot> snapshots=new HashMap<>(); final Map<UUID,String> teams=new HashMap<>(); final boolean guildMatch;
        Match(String id,boolean guildMatch){this.id=id;this.guildMatch=guildMatch;}
    }
    private static final class GuildChallenge {
        final String id; final GuildManager.Guild red; final GuildManager.Guild blue;
        final Set<UUID> redPlayers=new LinkedHashSet<>(); final Set<UUID> bluePlayers=new LinkedHashSet<>();
        GuildChallenge(String id,GuildManager.Guild red,GuildManager.Guild blue){this.id=id;this.red=red;this.blue=blue;}
    }

    private final LifestealCore plugin; private final GuildManager guilds;
    private final Map<UUID,UUID> pendingDuels=new HashMap<>(); private final Map<UUID,Match> activeByPlayer=new HashMap<>();
    private final Map<UUID,GuildChallenge> pendingGuildChallenges=new HashMap<>(); private final Map<UUID,GuildChallenge> queuedGuilds=new HashMap<>();
    private final Map<UUID,Snapshot> respawnSnapshots=new HashMap<>();
    private World arenaWorld; private int arenaIndex;

    public DuelManager(LifestealCore plugin,GuildManager guilds,EconomyManager economy){this.plugin=plugin;this.guilds=guilds;}

    private World arenaWorld(){
        String name=plugin.getConfig().getString("duels.world-name","lsc_duels");
        arenaWorld=Bukkit.getWorld(name);
        if(arenaWorld==null)arenaWorld=new WorldCreator(name).type(WorldType.FLAT).generateStructures(false).createWorld();
        return arenaWorld;
    }
    private Location[] buildArena(){
        World world=arenaWorld();if(world==null)return null;
        int slot=arenaIndex++,x=(slot%10)*70,z=(slot/10)*70,y=world.getHighestBlockYAt(x,z)+1;
        for(int dx=-12;dx<=12;dx++)for(int dz=-12;dz<=12;dz++){
            boolean edge=Math.abs(dx)==12||Math.abs(dz)==12;
            world.getBlockAt(x+dx,y-1,z+dz).setType(edge?Material.POLISHED_BLACKSTONE_BRICKS:Material.SMOOTH_STONE,false);
            world.getBlockAt(x+dx,y,z+dz).setType(edge?Material.BLACKSTONE_WALL:Material.AIR,false);
            world.getBlockAt(x+dx,y+1,z+dz).setType(edge?Material.BLACKSTONE_WALL:Material.AIR,false);
        }
        world.getBlockAt(x-5,y,z).setType(Material.RED_CONCRETE,false);
        world.getBlockAt(x+5,y,z).setType(Material.BLUE_CONCRETE,false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING,false);
        return new Location[]{new Location(world,x-5.5,y,z+0.5),new Location(world,x+5.5,y,z+0.5)};
    }
    private static ItemStack copy(ItemStack item){return item==null?null:item.clone();}
    private static ItemStack[] cloneItems(ItemStack[] items){ItemStack[] result=new ItemStack[items.length];for(int i=0;i<items.length;i++)result[i]=copy(items[i]);return result;}

    private void begin(Match match,Map<UUID,String> teams){
        Location[] spawns=buildArena();
        if(spawns==null){for(UUID id:match.participants){Player p=Bukkit.getPlayer(id);if(p!=null)Msg.err(p,"The duel arena could not be created");}return;}
        for(UUID id:match.participants){
            Player p=Bukkit.getPlayer(id);if(p==null)continue;
            Snapshot snapshot=new Snapshot(p);match.snapshots.put(id,snapshot);match.alive.add(id);
            match.teams.put(id,teams.getOrDefault(id,""));activeByPlayer.put(id,match);
            p.teleport("RED".equals(match.teams.get(id))?spawns[0]:spawns[1]);
            p.setHealth(p.getMaxHealth());p.setFoodLevel(20);p.setSaturation(20);
            p.sendMessage(Component.text(match.guildMatch?"Guild duel started!":"Duel started! First death loses.",NamedTextColor.GOLD));
        }
    }
    private void restore(Player player,Snapshot snapshot){
        player.teleport(snapshot.location);PlayerInventory inv=player.getInventory();
        inv.setContents(cloneItems(snapshot.contents));inv.setArmorContents(cloneItems(snapshot.armor));inv.setItemInOffHand(copy(snapshot.offhand));
        player.setLevel(snapshot.level);player.setExp(snapshot.exp);player.setFoodLevel(snapshot.food);player.setSaturation(snapshot.saturation);
        player.setHealth(Math.max(0.5,Math.min(player.getMaxHealth(),snapshot.health)));player.setFireTicks(0);player.setFallDistance(0);
    }
    private void finish(Match match,String winningTeam,UUID individualWinner){
        if(match==null)return;
        for(UUID id:new ArrayList<>(match.participants)){
            activeByPlayer.remove(id);Player p=Bukkit.getPlayer(id);Snapshot snapshot=match.snapshots.get(id);
            if(p!=null&&snapshot!=null){if(p.isDead())respawnSnapshots.put(id,snapshot);else restore(p,snapshot);}
        }
        if(match.guildMatch)Bukkit.broadcast(Component.text(winningTeam==null?"Guild duel ended in a draw":winningTeam+" guild won the duel",NamedTextColor.GOLD));
        else {Player winner=individualWinner==null?null:Bukkit.getPlayer(individualWinner);Bukkit.broadcast(Component.text(winner==null?"The duel ended in a draw":winner.getName()+" won a duel",NamedTextColor.GOLD));}
    }
    private void evaluateGuildEnd(Match match){
        boolean red=match.alive.stream().anyMatch(id->"RED".equals(match.teams.get(id)));
        boolean blue=match.alive.stream().anyMatch(id->"BLUE".equals(match.teams.get(id)));
        if(!red||!blue)finish(match,red?"RED":blue?"BLUE":null,null);
    }

    @EventHandler public void onDeath(PlayerDeathEvent event){
        Player player=event.getEntity();UUID id=player.getUniqueId();Match match=activeByPlayer.get(id);if(match==null)return;
        event.setKeepInventory(true);event.setKeepLevel(true);event.getDrops().clear();event.setDroppedExp(0);
        Snapshot snapshot=match.snapshots.get(id);if(snapshot!=null)respawnSnapshots.put(id,snapshot);
        match.alive.remove(id);activeByPlayer.remove(id);
        if(match.guildMatch)evaluateGuildEnd(match);
        else {
            UUID killer=player.getKiller()==null?null:player.getKiller().getUniqueId();
            if(killer!=null&&!match.alive.contains(killer))killer=null;
            finish(match,null,killer);
        }
    }
    @EventHandler public void onRespawn(PlayerRespawnEvent event){
        Snapshot snapshot=respawnSnapshots.remove(event.getPlayer().getUniqueId());
        if(snapshot!=null){event.setRespawnLocation(snapshot.location);Bukkit.getScheduler().runTask(plugin,()->restore(event.getPlayer(),snapshot));}
    }
    @EventHandler public void onQuit(PlayerQuitEvent event){
        UUID id=event.getPlayer().getUniqueId();pendingDuels.remove(id);
        UUID challenger=pendingDuels.entrySet().stream().filter(e->e.getValue().equals(id)).map(Map.Entry::getKey).findFirst().orElse(null);
        if(challenger!=null)pendingDuels.remove(challenger);
        Match match=activeByPlayer.remove(id);
        if(match!=null){
            Snapshot snapshot=match.snapshots.get(id);if(snapshot!=null)restore(event.getPlayer(),snapshot);
            match.alive.remove(id);
            if(match.guildMatch)evaluateGuildEnd(match);
            else finish(match,null,match.alive.stream().findFirst().orElse(null));
        }
        GuildChallenge challenge=queuedGuilds.values().stream().filter(c->c.redPlayers.contains(id)||c.bluePlayers.contains(id)).findFirst().orElse(null);
        if(challenge!=null){challenge.redPlayers.remove(id);challenge.bluePlayers.remove(id);}
    }

    public TabExecutor duelCommand(){
        return new TabExecutor(){
            @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
                if(!(sender instanceof Player player)){Msg.err(sender,"Only players can duel");return true;}
                if(args.length==0){Msg.info(player,"Usage: /duel <player|accept|deny|forfeit>");return true;}
                String sub=args[0].toLowerCase(Locale.ROOT);
                if(sub.equals("accept")){
                    UUID challenger=pendingDuels.remove(player.getUniqueId());
                    if(challenger==null||Bukkit.getPlayer(challenger)==null){Msg.err(player,"No pending duel request");return true;}
                    if(activeByPlayer.containsKey(player.getUniqueId())||activeByPlayer.containsKey(challenger)){Msg.err(player,"One of the players is already duelling");return true;}
                    Match match=new Match(UUID.randomUUID().toString(),false);match.participants.add(challenger);match.participants.add(player.getUniqueId());
                    begin(match,Map.of(challenger,"RED",player.getUniqueId(),"BLUE"));return true;
                }
                if(sub.equals("deny")){
                    UUID challenger=pendingDuels.remove(player.getUniqueId());if(challenger==null){Msg.err(player,"No pending duel request");return true;}
                    Player other=Bukkit.getPlayer(challenger);if(other!=null)Msg.err(other,player.getName()+" declined your duel");Msg.info(player,"Duel request declined");return true;
                }
                if(sub.equals("forfeit")){
                    Match match=activeByPlayer.remove(player.getUniqueId());if(match==null){Msg.err(player,"You are not in a duel");return true;}
                    match.alive.remove(player.getUniqueId());Snapshot snapshot=match.snapshots.get(player.getUniqueId());if(snapshot!=null)restore(player,snapshot);
                    if(match.guildMatch)evaluateGuildEnd(match);else finish(match,null,match.alive.stream().findFirst().orElse(null));return true;
                }
                Player target=Bukkit.getPlayerExact(args[0]);
                if(target==null||target.equals(player)){Msg.err(player,"Choose another online player");return true;}
                if(activeByPlayer.containsKey(player.getUniqueId())||activeByPlayer.containsKey(target.getUniqueId())){Msg.err(player,"One of the players is already duelling");return true;}
                pendingDuels.put(target.getUniqueId(),player.getUniqueId());
                Msg.ok(player,"Duel request sent to {player}","player",target.getName());
                Msg.info(target,player.getName()+" challenged you. Use /duel accept or /duel deny.");return true;
            }
            @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
                if(args.length==1){List<String> values=new ArrayList<>(List.of("accept","deny","forfeit"));for(Player p:Bukkit.getOnlinePlayers())if(!p.equals(sender))values.add(p.getName());return values.stream().filter(s->s.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))).toList();}return List.of();
            }
        };
    }

    public TabExecutor guildDuelCommand(){
        return new TabExecutor(){
            @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
                if(!(sender instanceof Player player)){Msg.err(sender,"Only players can use guild duels");return true;}
                if(args.length==0){Msg.info(player,"Usage: /gduel <guild|accept|join|leave|start>");return true;}
                String sub=args[0].toLowerCase(Locale.ROOT);
                if(sub.equals("accept")){
                    GuildManager.Guild target=guilds.guildOf(player.getUniqueId());
                    if(target==null||!guilds.isLeader(target,player.getUniqueId())){Msg.err(player,"Only a guild leader can accept a guild duel");return true;}
                    GuildChallenge challenge=pendingGuildChallenges.remove(target.leader());
                    if(challenge==null){Msg.err(player,"No pending guild challenge");return true;}
                    queuedGuilds.put(challenge.red.leader(),challenge);queuedGuilds.put(challenge.blue.leader(),challenge);
                    Msg.ok(player,"Guild duel accepted. Both teams can now use /gduel join");return true;
                }
                if(sub.equals("join")){
                    GuildManager.Guild guild=guilds.guildOf(player.getUniqueId());if(guild==null){Msg.err(player,"You are not in a guild");return true;}
                    if(activeByPlayer.containsKey(player.getUniqueId())){Msg.err(player,"You are already in a duel");return true;}
                    GuildChallenge challenge=queuedGuilds.values().stream().filter(c->c.red.id().equals(guild.id())||c.blue.id().equals(guild.id())).findFirst().orElse(null);
                    if(challenge==null){Msg.err(player,"Your guild has no accepted duel");return true;}
                    (challenge.red.id().equals(guild.id())?challenge.redPlayers:challenge.bluePlayers).add(player.getUniqueId());
                    Msg.ok(player,"You joined your guild duel roster");return true;
                }
                if(sub.equals("leave")){
                    GuildChallenge challenge=queuedGuilds.values().stream().filter(c->c.redPlayers.contains(player.getUniqueId())||c.bluePlayers.contains(player.getUniqueId())).findFirst().orElse(null);
                    if(challenge!=null){challenge.redPlayers.remove(player.getUniqueId());challenge.bluePlayers.remove(player.getUniqueId());}
                    Msg.info(player,"You left the guild duel roster");return true;
                }
                if(sub.equals("start")){
                    GuildManager.Guild guild=guilds.guildOf(player.getUniqueId());
                    if(guild==null||!guilds.isLeader(guild,player.getUniqueId())){Msg.err(player,"Only a guild leader can start a guild duel");return true;}
                    GuildChallenge challenge=queuedGuilds.get(guild.leader());if(challenge==null){Msg.err(player,"Your guild has no accepted duel");return true;}
                    if(challenge.redPlayers.size()<2||challenge.bluePlayers.size()<2){Msg.err(player,"Each guild needs at least two players in the roster");return true;}
                    Match match=new Match(challenge.id,true);Map<UUID,String> teams=new HashMap<>();
                    for(UUID id:challenge.redPlayers)if(Bukkit.getPlayer(id)!=null){match.participants.add(id);teams.put(id,"RED");}
                    for(UUID id:challenge.bluePlayers)if(Bukkit.getPlayer(id)!=null){match.participants.add(id);teams.put(id,"BLUE");}
                    if(match.participants.size()<4){Msg.err(player,"At least two online players per guild are required");return true;}
                    queuedGuilds.remove(challenge.red.leader());queuedGuilds.remove(challenge.blue.leader());begin(match,teams);return true;
                }
                GuildManager.Guild own=guilds.guildOf(player.getUniqueId());
                if(own==null||!guilds.isLeader(own,player.getUniqueId())){Msg.err(player,"Only guild leaders can challenge another guild");return true;}
                GuildManager.Guild target=guilds.byName(args[0]);
                if(target==null||target.id().equals(own.id())){Msg.err(player,"Choose another existing guild");return true;}
                if(pendingGuildChallenges.values().stream().anyMatch(c->c.red.id().equals(own.id())||c.blue.id().equals(own.id()))){Msg.err(player,"Your guild already has a pending challenge");return true;}
                GuildChallenge challenge=new GuildChallenge(UUID.randomUUID().toString(),own,target);pendingGuildChallenges.put(target.leader(),challenge);
                Player leader=Bukkit.getPlayer(target.leader());if(leader!=null)Msg.info(leader,own.name()+" challenged your guild. Use /gduel accept.");
                Msg.ok(player,"Guild duel challenge sent to {guild}","guild",target.name());return true;
            }
            @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
                if(args.length==1){List<String> values=new ArrayList<>(List.of("accept","join","leave","start"));for(GuildManager.Guild g:guilds.allGuilds())values.add(g.name());return values.stream().filter(v->v.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))).toList();}return List.of();
            }
        };
    }
    public int activeDuels(){return (int)activeByPlayer.values().stream().distinct().count();}
    public void shutdown(){for(Match match:new HashSet<>(activeByPlayer.values()))finish(match,null,null);}
}