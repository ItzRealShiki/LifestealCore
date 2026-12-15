package de.itzrealshiki.raft.items;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import de.itzrealshiki.raft.fishing.FishCatalog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class RaftItems {

    private final RaftSurvivalPlugin plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey fishKey;

    private static final Map<String, Resource> RESOURCES = Map.of(
            "raft_plank", new Resource(Material.SPRUCE_PLANKS, "Floß-Planke", "Zum Erweitern deines Floßes.", NamedTextColor.GOLD),
            "driftwood", new Resource(Material.STICK, "Treibholz", "Vom Meer angespültes Holz.", NamedTextColor.GRAY),
            "plastic", new Resource(Material.SLIME_BALL, "Plastik", "Treibgut, das du weiterverarbeiten kannst.", NamedTextColor.WHITE),
            "scrap", new Resource(Material.IRON_NUGGET, "Metallschrott", "Nützliches Material aus dem Ozean.", NamedTextColor.YELLOW),
            "seaweed", new Resource(Material.KELP, "Seetang", "Eine vielseitige Meeresressource.", NamedTextColor.GREEN)
    );

    public RaftItems(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "raft_item");
        this.fishKey = new NamespacedKey(plugin, "fish_id");
    }

    public ItemStack createResource(String id, int amount) {
        if ("fresh_water".equalsIgnoreCase(id)) {
            return createFreshWater(amount);
        }
        if ("drift_net".equalsIgnoreCase(id)) {
            return createTagged(Material.FISHING_ROD, "drift_net", "Treibgut-Netz",
                    "Rechtsklick, um schwimmendes Treibgut in deiner Nähe einzusammeln.",
                    NamedTextColor.AQUA, 1);
        }

        Resource resource = RESOURCES.get(id.toLowerCase());
        if (resource == null) {
            return null;
        }
        return createTagged(resource.material(), id, resource.name(), resource.description(), resource.color(), amount);
    }

    public ItemStack createFreshWater(int amount) {
        ItemStack stack = new ItemStack(Material.POTION);
        ItemMeta rawMeta = stack.getItemMeta();
        if (rawMeta instanceof PotionMeta meta) {
            meta.setBasePotionType(PotionType.WATER);
            meta.displayName(Component.text("Frisches Wasser", NamedTextColor.AQUA));
            meta.lore(List.of(Component.text("Stellt " + plugin.thirstFromWater() + "% Durst wieder her.", NamedTextColor.GRAY)));
            meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, "fresh_water");
            stack.setItemMeta(meta);
        }
        stack.setAmount(Math.max(1, Math.min(amount, stack.getMaxStackSize())));
        return stack;
    }

    public ItemStack createTagged(Material material, String id, String name, String description,
                                  NamedTextColor color, int amount) {
        ItemStack stack = new ItemStack(material, Math.max(1, Math.min(amount, material.getMaxStackSize())));
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, color));
        meta.lore(List.of(Component.text(description, NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id);
        stack.setItemMeta(meta);
        return stack;
    }

    public ItemStack createFish(FishCatalog.FishSpecies fish) {
        ItemStack stack = new ItemStack(fish.material());
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(fish.name(), fish.color()));
        meta.lore(List.of(
                Component.text("Seltenheit: " + fish.rarity(), NamedTextColor.GRAY),
                Component.text(fish.description(), NamedTextColor.DARK_GRAY),
                Component.text("RaftSurvival – Fischsammlung", NamedTextColor.DARK_AQUA)
        ));
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, "fish");
        meta.getPersistentDataContainer().set(fishKey, PersistentDataType.STRING, fish.id());
        stack.setItemMeta(meta);
        return stack;
    }

    public boolean isCustom(ItemStack stack, String id) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return false;
        }
        String stored = stack.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        return id.equals(stored);
    }

    public String customId(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return null;
        }
        return stack.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
    }

    public ItemStack createById(String id, int amount) {
        ItemStack resource = createResource(id, amount);
        if (resource != null) {
            return resource;
        }
        FishCatalog.FishSpecies fish = plugin.fish().find(id);
        if (fish == null) {
            return null;
        }
        ItemStack fishStack = createFish(fish);
        fishStack.setAmount(Math.max(1, Math.min(amount, fishStack.getMaxStackSize())));
        return fishStack;
    }

    public ItemStack randomDebris() {
        String[] ids = {"driftwood", "plastic", "scrap", "seaweed"};
        String id = ids[ThreadLocalRandom.current().nextInt(ids.length)];
        return createResource(id, 1);
    }

    private record Resource(Material material, String name, String description, NamedTextColor color) {
    }
}
