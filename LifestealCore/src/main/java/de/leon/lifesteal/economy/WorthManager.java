package de.leon.lifesteal.economy;

import de.leon.lifesteal.LifestealCore;
import de.leon.lifesteal.util.Msg;
import de.leon.lifesteal.util.Num;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public final class WorthManager implements Listener {
    private static final String PREFIX = "Worth: ";
    private record Value(double amount, Currency currency) {}
    private final LifestealCore plugin;
    private final Map<Material, Value> prices = new TreeMap<>();

    public WorthManager(LifestealCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        prices.clear();
        var sell = plugin.getConfig().getConfigurationSection("sell-prices");
        if (sell != null) {
            for (String key : sell.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                double amount = plugin.getConfig().getDouble("sell-prices." + key + ".price", -1);
                Currency currency = Currency.parse(plugin.getConfig().getString("sell-prices." + key + ".currency", "money"));
                if (material != null && !material.isAir() && currency != null && Double.isFinite(amount) && amount >= 0) {
                    prices.put(material, new Value(amount, currency));
                }
            }
        }
        var fallback = plugin.getConfig().getConfigurationSection("worth.prices");
        if (fallback != null) {
            for (String key : fallback.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                double amount = plugin.getConfig().getDouble("worth.prices." + key, -1);
                if (material != null && !material.isAir() && !prices.containsKey(material) && Double.isFinite(amount) && amount >= 0) {
                    prices.put(material, new Value(amount, Currency.MONEY));
                }
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) updateInventory(player);
    }

    public double unitWorth(ItemStack item) {
        Value value = item == null ? null : prices.get(item.getType());
        return value == null ? -1 : value.amount();
    }

    public void updateItem(ItemStack item) {
        if (item == null || item.getType().isAir()) return;
        Value value = prices.get(item.getType());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.removeIf(line -> PlainTextComponentSerializer.plainText().serialize(line).startsWith(PREFIX));
        if (value != null) {
            lore.add(Component.text(PREFIX + Num.format(value.amount()) + " " + value.currency().display() + " each", NamedTextColor.GOLD));
        }
        meta.lore(lore.isEmpty() ? null : lore);
        item.setItemMeta(meta);
    }

    private void updateInventory(Player player) {
        for (ItemStack item : player.getInventory().getContents()) updateItem(item);
        for (ItemStack item : player.getInventory().getArmorContents()) updateItem(item);
        updateItem(player.getInventory().getItemInOffHand());
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> updateInventory(event.getPlayer()));
    }
    @EventHandler public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player) updateItem(event.getItem().getItemStack());
    }
    @EventHandler public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        Bukkit.getScheduler().runTask(plugin, () -> updateInventory(player));
    }

    public TabExecutor command() {
        return new TabExecutor() {
            @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
                if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
                    if (!sender.hasPermission("Admin.Core")) { Msg.err(sender, "You do not have permission to do this"); return true; }
                    reload(); Msg.ok(sender, "Worth prices reloaded"); return true;
                }
                if (!(sender instanceof Player player)) { Msg.err(sender, "Only players can check an item in hand"); return true; }
                ItemStack item = player.getInventory().getItemInMainHand();
                if (item.getType().isAir()) { Msg.err(player, "Hold an item in your main hand first"); return true; }
                Value value = prices.get(item.getType());
                if (value == null) { Msg.info(player, "{item} has no configured value", "item", pretty(item.getType())); return true; }
                Msg.info(player, "{item} | Unit value: {unit} {currency} | Amount: {amount} | Stack value: {total} {currency}",
                        "item", pretty(item.getType()), "unit", Num.format(value.amount()), "currency", value.currency().display(),
                        "amount", item.getAmount(), "total", Num.format(value.amount() * item.getAmount()));
                return true;
            }
            @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
                return args.length == 1 && sender.hasPermission("Admin.Core") && "reload".startsWith(args[0].toLowerCase(Locale.ROOT))
                        ? List.of("reload") : List.of();
            }
        };
    }

    private String pretty(Material material) {
        StringBuilder out = new StringBuilder();
        for (String part : material.name().toLowerCase(Locale.ROOT).split("_")) {
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return out.toString();
    }
}