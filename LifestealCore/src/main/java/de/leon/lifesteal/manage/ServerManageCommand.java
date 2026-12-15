package de.leon.lifesteal.manage;

import de.leon.lifesteal.LifestealCore;
import de.leon.lifesteal.dungeon.DungeonManager;
import de.leon.lifesteal.duel.DuelManager;
import de.leon.lifesteal.guild.GuildManager;
import de.leon.lifesteal.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ServerManageCommand implements TabExecutor, Listener {
    private static final class Holder implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory(){return inventory;}
    }
    private final LifestealCore plugin;
    private final GuildManager guilds;
    private final DungeonManager dungeons;
    private final DuelManager duels;

    public ServerManageCommand(LifestealCore plugin,GuildManager guilds,DungeonManager dungeons,DuelManager duels){
        this.plugin=plugin;this.guilds=guilds;this.dungeons=dungeons;this.duels=duels;
    }

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!sender.hasPermission("Admin.Core")){Msg.err(sender,"You do not have permission to do this");return true;}
        if(args.length>0&&args[0].equalsIgnoreCase("status")){
            Msg.info(sender,"Guilds: {guilds} | Active dungeon runs: {dungeons} | Active duels: {duels}",
                    "guilds",guilds==null?0:guilds.allGuilds().size(),"dungeons",dungeons==null?0:dungeons.activeRuns(),"duels",duels==null?0:duels.activeDuels());
            Msg.info(sender,"World reset: {status}","status",plugin.worldResetManager()==null?"not loaded":plugin.worldResetManager().status());
            return true;
        }
        if(args.length>0&&args[0].equalsIgnoreCase("help")){
            Msg.info(sender,"/manage — open the admin dashboard");Msg.info(sender,"/manage status — show system status");return true;
        }
        if(!(sender instanceof Player player)){Msg.err(sender,"Only players can open the management dashboard");return true;}
        open(player);return true;
    }

    private void open(Player player){
        Holder holder=new Holder();
        holder.inventory=Bukkit.createInventory(holder,54,Component.text("LifestealCore Management",NamedTextColor.DARK_AQUA));
        ItemStack pane=new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta paneMeta=pane.getItemMeta();paneMeta.displayName(Component.text(" "));pane.setItemMeta(paneMeta);
        for(int i=0;i<54;i++)holder.inventory.setItem(i,pane);
        set(holder.inventory,10,Material.GOLD_INGOT,"Economy",List.of("Money and Rubies","Commands: /bal, /pay, /rubies, /worth, /eco"));
        set(holder.inventory,12,Material.SHIELD,"Guilds",List.of("Registered guilds: "+(guilds==null?0:guilds.allGuilds().size()),"Use /guild info and /guild bank"));
        set(holder.inventory,14,Material.IRON_SWORD,"Dungeons",List.of("Active runs: "+(dungeons==null?0:dungeons.activeRuns()),"Use /dungeon <easy|normal|hard>"));
        set(holder.inventory,16,Material.DIAMOND_SWORD,"Duels",List.of("Active duels: "+(duels==null?0:duels.activeDuels()),"Use /duel <player> and /gduel <guild>"));
        set(holder.inventory,29,Material.SKELETON_SKULL,"Bounty",List.of(plugin.isModuleEnabled("bounty")?"Enabled":"Disabled","Use /bounty"));
        set(holder.inventory,31,Material.COMMAND_BLOCK,"World Reset",List.of("Status: "+(plugin.worldResetManager()==null?"Not loaded":plugin.worldResetManager().status()),"One-time reset is backup-first","See world-reset.yml"));
        set(holder.inventory,49,Material.BARRIER,"Close",List.of("Close this menu"));
        player.openInventory(holder.inventory);
    }

    private void set(Inventory inv,int slot,Material material,String name,List<String> lore){
        ItemStack item=new ItemStack(material);ItemMeta meta=item.getItemMeta();
        meta.displayName(Component.text(name,NamedTextColor.AQUA));
        List<Component> lines=new ArrayList<>();for(String line:lore)lines.add(Component.text(line,NamedTextColor.GRAY));
        meta.lore(lines);item.setItemMeta(meta);inv.setItem(slot,item);
    }

    @EventHandler public void onClick(InventoryClickEvent event){
        if(!(event.getWhoClicked() instanceof Player player))return;
        if(!(event.getView().getTopInventory().getHolder(false) instanceof Holder))return;
        event.setCancelled(true);if(event.getClickedInventory()!=event.getView().getTopInventory())return;
        switch(event.getRawSlot()){
            case 10->{player.closeInventory();Msg.info(player,"Economy: /bal, /balance, /pay, /payrubies, /rubies, /worth and /eco");}
            case 12->{player.closeInventory();Msg.info(player,"Guilds: /guild create, invite, accept, info, bank and dungeon");}
            case 14->{player.closeInventory();Msg.info(player,"Active dungeon runs: {count}","count",dungeons==null?0:dungeons.activeRuns());}
            case 16->{player.closeInventory();Msg.info(player,"Duels: /duel <player> and /gduel <guild>");}
            case 29->{player.closeInventory();Msg.info(player,"Bounty command: /bounty");}
            case 31->{player.closeInventory();Msg.info(player,"World reset: {status}. Review plugins/LifestealCore/world-reset.yml before enabling it.","status",plugin.worldResetManager()==null?"not loaded":plugin.worldResetManager().status());}
            case 49->player.closeInventory();
            default->{}
        }
    }

    @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
        return args.length==1?List.of("status","help").stream().filter(s->s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList():List.of();
    }
}