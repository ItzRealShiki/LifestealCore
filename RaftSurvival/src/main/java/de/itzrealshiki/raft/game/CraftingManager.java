package de.itzrealshiki.raft.game;

import de.itzrealshiki.raft.RaftSurvivalPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CraftingManager {
    private final RaftSurvivalPlugin plugin;
    private final Map<Integer, String> slots = Map.of(
            10, "raft_plank",
            11, "raft_rail",
            12, "raft_storage",
            14, "water_purifier",
            15, "grill",
            16, "raft_lantern"
    );
    private final Map<String, Recipe> recipes = new LinkedHashMap<>();

    public CraftingManager(RaftSurvivalPlugin plugin) {
        this.plugin = plugin;
        recipes.put("raft_plank", new Recipe(2, Map.of("driftwood", 2),
                "Verarbeitet Treibholz zu zwei stabilen Planken."));
        recipes.put("raft_rail", new Recipe(2, Map.of("raft_plank", 2, "scrap", 1),
                "Eine einfache Sicherung für die Floßkante."));
        recipes.put("raft_storage", new Recipe(1, Map.of("raft_plank", 6, "scrap", 2, "plastic", 2),
                "Ein zusätzlicher Lager-Container."));
        recipes.put("water_purifier", new Recipe(1, Map.of("raft_plank", 6, "scrap", 4, "plastic", 2),
                "Reinigt gesammeltes Salzwasser zu Trinkwasser."));
        recipes.put("grill", new Recipe(1, Map.of("raft_plank", 5, "scrap", 3),
                "Zum Garen deiner selbst gefangenen Fische."));
        recipes.put("raft_lantern", new Recipe(1, Map.of("scrap", 2, "plastic", 1),
                "Eine Lichtquelle für dein Floß."));
    }

    public void open(Player player) {
        MenuHolder holder = new MenuHolder();
        Inventory inventory = Bukkit.createInventory(holder, 27, Component.text("Floß-Werkbank", NamedTextColor.GOLD));
        holder.inventory = inventory;

        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        fillerMeta.displayName(Component.text(" "));
        filler.setItemMeta(fillerMeta);
        for (int slot = 0; slot < inventory.getSize(); slot++) inventory.setItem(slot, filler);

        for (Map.Entry<Integer, String> entry : slots.entrySet()) {
            String id = entry.getValue();
            Recipe recipe = recipes.get(id);
            ItemStack display = plugin.items().createById(id, recipe.outputAmount());
            if (display == null) continue;
            ItemMeta meta = display.getItemMeta();
            List<Component> lore = new java.util.ArrayList<>();
            lore.add(Component.text(recipe.description(), NamedTextColor.GRAY));
            lore.add(Component.text("Benötigt:", NamedTextColor.YELLOW));
            recipe.ingredients().forEach((ingredient, amount) ->
                    lore.add(Component.text(amount + "x " + displayName(ingredient), NamedTextColor.WHITE)));
            lore.add(Component.text("Linksklick zum Herstellen", NamedTextColor.AQUA));
            meta.lore(lore);
            display.setItemMeta(meta);
            inventory.setItem(entry.getKey(), display);
        }

        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.displayName(Component.text("Werkbank-Rezepte", NamedTextColor.GOLD));
        infoMeta.lore(List.of(
                Component.text("Treibgut wird hier zu Floß-Ausrüstung.", NamedTextColor.GRAY),
                Component.text("Du kannst jederzeit weitere Bauteile herstellen.", NamedTextColor.GRAY)
        ));
        info.setItemMeta(infoMeta);
        inventory.setItem(4, info);
        player.openInventory(inventory);
    }

    public void handleClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        String id = slots.get(event.getRawSlot());
        if (id == null) return;
        craft(player, id);
        open(player);
    }

    public void handleDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    private void craft(Player player, String id) {
        Recipe recipe = recipes.get(id);
        if (recipe == null) return;
        for (Map.Entry<String, Integer> ingredient : recipe.ingredients().entrySet()) {
            if (count(player, ingredient.getKey()) < ingredient.getValue()) {
                player.sendMessage(Component.text("Es fehlen Materialien: " + ingredient.getValue()
                        + "x " + displayName(ingredient.getKey()) + ".", NamedTextColor.RED));
                return;
            }
        }
        recipe.ingredients().forEach((ingredient, amount) -> remove(player, ingredient, amount));
        ItemStack output = plugin.items().createById(id, recipe.outputAmount());
        if (output != null) {
            player.getInventory().addItem(output).values().forEach(leftover ->
                    player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        }
        player.sendMessage(Component.text(displayName(id) + " hergestellt!", NamedTextColor.GREEN));
    }

    private int count(Player player, String id) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (id.equals(plugin.items().customId(stack))) count += stack.getAmount();
        }
        return count;
    }

    private void remove(Player player, String id, int amount) {
        int remaining = amount;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack stack = contents[i];
            if (!id.equals(plugin.items().customId(stack))) continue;
            int taken = Math.min(remaining, stack.getAmount());
            stack.setAmount(stack.getAmount() - taken);
            remaining -= taken;
            if (stack.getAmount() <= 0) contents[i] = null;
        }
        player.getInventory().setStorageContents(contents);
    }

    private String displayName(String id) {
        return switch (id) {
            case "raft_plank" -> "Floß-Planke";
            case "raft_rail" -> "Floß-Geländer";
            case "raft_storage" -> "Lagerfass";
            case "water_purifier" -> "Wasserfilter";
            case "grill" -> "Grill";
            case "raft_lantern" -> "Floß-Laterne";
            case "driftwood" -> "Treibholz";
            case "plastic" -> "Plastik";
            case "scrap" -> "Metallschrott";
            default -> id;
        };
    }

    private record Recipe(int outputAmount, Map<String, Integer> ingredients, String description) { }

    private static final class MenuHolder implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }
}
