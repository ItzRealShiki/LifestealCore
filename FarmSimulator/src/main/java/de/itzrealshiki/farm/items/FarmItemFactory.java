package de.itzrealshiki.farm.items;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class FarmItemFactory {
    private final FarmSimulatorPlugin plugin;

    public FarmItemFactory(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    public ItemStack createStarterHoe() {
        ItemStack hoe = new ItemStack(Material.WOODEN_HOE);
        ItemMeta meta = hoe.getItemMeta();
        meta.displayName(Component.text("Wooden Hoe", NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        meta.getPersistentDataContainer().set(plugin.itemIdKey(), PersistentDataType.STRING, "starter_wooden_hoe");
        hoe.setItemMeta(meta);
        return hoe;
    }

    public ItemStack createWhiteSeeds(int amount) {
        ItemStack seeds = new ItemStack(Material.WHEAT_SEEDS, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = seeds.getItemMeta();
        meta.displayName(Component.text("White Seeds", NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(plugin.itemIdKey(), PersistentDataType.STRING, "white_seed");
        seeds.setItemMeta(meta);
        return seeds;
    }

    public String getCustomId(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer()
                .get(plugin.itemIdKey(), PersistentDataType.STRING);
    }

    public boolean isCustom(ItemStack item, String id) {
        return id.equals(getCustomId(item));
    }
}
