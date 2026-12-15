package de.leon.lifesteal.dungeon;

import de.leon.lifesteal.LifestealCore;
import de.leon.lifesteal.economy.Currency;
import de.leon.lifesteal.economy.EconomyManager;
import de.leon.lifesteal.guild.GuildManager;
import de.leon.lifesteal.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

public final class DungeonManager implements Listener {
    private enum Difficulty {
        EASY(3,250,0,40), NORMAL(4,600,1,65), HARD(5,1200,3,100);
        final int waves; final double money; final double rubies; final int guildXp;
        Difficulty(int waves,double money,double rubies,int guildXp){this.waves=waves;this.money=money;this.rubies=rubies;this.guildXp=guildXp;}
        static Difficulty parse(String input){try{return valueOf(input.toUpperCase(Locale.ROOT));}catch(Exception ex){return null;}}
    }
    private static final class Run {
        final String id; final Difficulty difficulty; final String guildName;
        final Set<UUID> players=new LinkedHashSet<>(); final Map<UUID,Location> returns=new HashMap<>();
        int wave; int alive; boolean ending;
        Run(String id,Difficulty difficulty,String guildName){this.id=id;this.difficulty=difficulty;this.guildName=guildName;}
    }
    private final LifestealCore plugin; private final EconomyManager economy; private final GuildManager guilds;
    private final NamespacedKey runKey; private final Map<String,Run> runs=new HashMap<>();
    private final Map<UUID,Run> byPlayer=new HashMap<>(); private final Map<UUID,Location> deadReturns=new HashMap<>();
    private World dungeonWorld; private int nextArena;

    public DungeonManager(LifestealCore plugin,EconomyManager economy,GuildManager guilds){
        this.plugin=plugin;this.economy=economy;this.guilds=guilds;this.runKey=new NamespacedKey(plugin,"dungeon_run");
    }
    private World world(){
        String name=plugin.getConfig().getString("dungeons.world-name","lsc_dungeons");
        dungeonWorld=Bukkit.getWorld(name);
        if(dungeonWorld==null)dungeonWorld=new WorldCreator(name).type(WorldType.FLAT).generateStructures(false).createWorld();
        return dungeonWorld;
    }
    public boolean inRun(UUID id){return byPlayer.containsKey(id);}
    private void start(Player initiator,Collection<Player> participants,String guildName,String difficultyName){
        Difficulty difficulty=Difficulty.parse(difficultyName);
        if(difficulty==null){Msg.err(initiator,"Choose easy, normal or hard");return;}
        if(participants.isEmpty()){Msg.err(initiator,"No available participants");return;}
        for(Player p:participants)if(byPlayer.containsKey(p.getUniqueId())){Msg.err(initiator,p.getName()+" is already in a dungeon run");return;}
        World world=world();if(world==null){Msg.err(initiator,"Dungeon world could not be created");return;}
        int slot=nextArena++,centerX=(slot%10)*80,centerZ=(slot/10)*80;
        int floorY=world.getHighestBlockYAt(centerX,centerZ)+1;buildArena(world,centerX,floorY,centerZ);
        Run run=new Run(UUID.randomUUID().toString(),difficulty,guildName);runs.put(run.id,run);
        int index=0;
        for(Player p:participants){
            UUID id=p.getUniqueId();run.players.add(id);run.returns.put(id,p.getLocation().clone());byPlayer.put(id,run);
            p.teleport(new Location(world,centerX+(index++-participants.size()/2.0)*2.0,floorY+1,centerZ+3));
            p.sendMessage(Component.text("Dungeon started: "+difficulty.name()+" | Clear every wave to claim your reward.",NamedTextColor.GOLD));
        }
        spawnWave(run,new Location(world,centerX,floorY+1,centerZ-4));
    }
    public void startGuild(Player initiator,GuildManager.Guild guild,String difficulty){
        List<Player> members=guild.memberIds().stream().map(Bukkit::getPlayer).filter(Objects::nonNull)
                .filter(p->p.getWorld().equals(initiator.getWorld())&&p.getLocation().distanceSquared(initiator.getLocation())<=32*32).toList();
        if(members.size()<2){Msg.err(initiator,"Bring at least one online guild member within 32 blocks");return;}
        start(initiator,members,guild.name(),difficulty);
    }
    private void buildArena(World world,int x,int y,int z){
        for(int dx=-12;dx<=12;dx++)for(int dz=-12;dz<=12;dz++){
            boolean edge=Math.abs(dx)==12||Math.abs(dz)==12;
            world.getBlockAt(x+dx,y-1,z+dz).setType(edge?Material.DEEPSLATE_BRICKS:Material.POLISHED_DEEPSLATE,false);
            world.getBlockAt(x+dx,y,z+dz).setType(edge?Material.DEEPSLATE_BRICK_WALL:Material.AIR,false);
            world.getBlockAt(x+dx,y+1,z+dz).setType(edge?Material.DEEPSLATE_BRICK_WALL:Material.AIR,false);
        }
        world.setGameRule(GameRule.DO_MOB_SPAWNING,false);
    }
    private void spawnWave(Run run,Location center){
        if(run.ending)return;
        run.wave++;if(run.wave>run.difficulty.waves){finish(run,true);return;}
        int count=2+run.wave+(run.difficulty==Difficulty.HARD?2:0);run.alive=count;
        for(int i=0;i<count;i++){
            EntityType type=run.wave==run.difficulty.waves?EntityType.ZOMBIE:switch(i%3){case 0->EntityType.ZOMBIE;case 1->EntityType.SKELETON;default->EntityType.SPIDER;};
            Entity entity=center.getWorld().spawnEntity(center.clone().add((i%4)-2,0,(i/4)-1),type);
            if(entity instanceof LivingEntity living){
                living.getPersistentDataContainer().set(runKey,PersistentDataType.STRING,run.id);
                living.setRemoveWhenFarAway(false);
                if(run.wave==run.difficulty.waves){living.customName(Component.text("Dungeon Guardian",NamedTextColor.DARK_RED));living.setCustomNameVisible(true);living.setMaxHealth(60);living.setHealth(60);}
            }
        }
        for(UUID id:run.players){Player p=Bukkit.getPlayer(id);if(p!=null)p.sendMessage(Component.text("Wave "+run.wave+"/"+run.difficulty.waves+" — "+count+" enemies",NamedTextColor.YELLOW));}
    }
    @EventHandler public void onMobDeath(EntityDeathEvent event){
        String id=event.getEntity().getPersistentDataContainer().get(runKey,PersistentDataType.STRING);if(id==null)return;
        Run run=runs.get(id);if(run==null||run.ending)return;
        event.getDrops().clear();event.setDroppedExp(0);run.alive=Math.max(0,run.alive-1);
        if(run.alive==0)Bukkit.getScheduler().runTaskLater(plugin,()->{if(!run.ending)spawnWave(run,event.getEntity().getLocation());},40L);
    }
    @EventHandler public void onPlayerDeath(PlayerDeathEvent event){
        UUID id=event.getEntity().getUniqueId();Run run=byPlayer.remove(id);if(run==null)return;
        event.setKeepInventory(true);event.setKeepLevel(true);event.getDrops().clear();event.setDroppedExp(0);
        Location back=run.returns.get(id);if(back!=null)deadReturns.put(id,back);
        run.players.remove(id);if(run.players.isEmpty())finish(run,false);
    }
    @EventHandler public void onRespawn(PlayerRespawnEvent event){
        Location back=deadReturns.remove(event.getPlayer().getUniqueId());if(back!=null)event.setRespawnLocation(back);
    }
    @EventHandler public void onQuit(PlayerQuitEvent event){
        UUID id=event.getPlayer().getUniqueId();Run run=byPlayer.remove(id);if(run==null)return;
        Location back=run.returns.get(id);if(back!=null)event.getPlayer().teleport(back);
        run.players.remove(id);if(run.players.isEmpty())finish(run,false);
    }
    private void finish(Run run,boolean success){
        if(run==null||run.ending)return;run.ending=true;runs.remove(run.id);
        if(success){
            if(run.guildName!=null&&guilds!=null)guilds.creditDungeonReward(run.guildName,run.difficulty.money,run.difficulty.rubies,run.difficulty.guildXp);
            for(UUID id:run.players){
                Player p=Bukkit.getPlayer(id);if(p==null)continue;
                economy.deposit(id,Currency.MONEY,run.difficulty.money,"DUNGEON_REWARD",run.difficulty.name());
                if(run.difficulty.rubies>0)economy.deposit(id,Currency.GEMS,run.difficulty.rubies,"DUNGEON_REWARD",run.difficulty.name());
                Msg.ok(p,"Dungeon cleared! Reward: {money} Money and {rubies} Rubies","money",run.difficulty.money,"rubies",run.difficulty.rubies);
            }
        }else for(UUID id:run.players){Player p=Bukkit.getPlayer(id);if(p!=null)Msg.err(p,"Dungeon run ended without a reward");}
        for(UUID id:new ArrayList<>(run.players)){
            byPlayer.remove(id);Player p=Bukkit.getPlayer(id);Location back=run.returns.get(id);
            if(p!=null&&back!=null)Bukkit.getScheduler().runTaskLater(plugin,()->p.teleport(back),2L);
        }
        run.players.clear();
    }
    public TabExecutor command(){
        return new TabExecutor(){
            @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
                if(!(sender instanceof Player player)){Msg.err(sender,"Only players can enter dungeons");return true;}
                if(args.length==0){Msg.info(player,"Usage: /dungeon <easy|normal|hard>");return true;}
                if(byPlayer.containsKey(player.getUniqueId())){Msg.err(player,"You are already in a dungeon");return true;}
                start(player,List.of(player),null,args[0]);return true;
            }
            @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
                return args.length==1?List.of("easy","normal","hard").stream().filter(v->v.startsWith(args[0].toLowerCase(Locale.ROOT))).toList():List.of();
            }
        };
    }
    public int activeRuns(){return runs.size();}
    public void shutdown(){for(Run run:new ArrayList<>(runs.values()))finish(run,false);}
}