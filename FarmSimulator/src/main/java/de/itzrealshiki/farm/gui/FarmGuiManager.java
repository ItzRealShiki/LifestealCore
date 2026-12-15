package de.itzrealshiki.farm.gui;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import de.itzrealshiki.farm.data.FarmerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class FarmGuiManager implements Listener {
    private static final int[] CATEGORY_SLOTS = {1, 4, 7};
    private static final int[] SELL_SLOTS = {22};

    private final FarmSimulatorPlugin plugin;

    public FarmGuiManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    public void openTutorial(Player player) {
        MenuHolder holder = new MenuHolder("tutorial");
        Inventory inventory = create(holder, 27, "Your Farm");

        button(holder, 10, Material.DIRT, "Prepare your field", List.of(),
                p -> p.sendActionBar(Component.text("Use your Wooden Hoe on the 25 Dirt blocks.", NamedTextColor.YELLOW)));
        button(holder, 13, plugin.items().createWhiteSeeds(1), "Plant White Seeds", List.of(),
                this::openShop);
        button(holder, 16, Material.WHEAT, "Harvest and sell", List.of(),
                this::openSell);
        button(holder, 22, Material.EMERALD, "Start farming", List.of(), Player::closeInventory);

        player.openInventory(inventory);
    }

    public void openShop(Player player) {
        openShopCategory(player, "crops");
    }

    private void openShopCategory(Player player, String category) {
        MenuHolder holder = new MenuHolder("shop_" + category);
        Inventory inventory = create(holder, 54, "Farmer's Market");
        drawCategoryBar(holder, category);

        switch (category) {
            case "hoes" -> button(holder, 22, plugin.items().createStarterHoe(), "Wooden Hoe", List.of(),
                    p -> p.sendActionBar(Component.text("Already unlocked.", NamedTextColor.GREEN)));
            case "crops" -> {
                int packSize = plugin.seedPackSize();
                int price = plugin.seedPackPrice();
                button(holder, 22, plugin.items().createWhiteSeeds(packSize), "White Seeds x" + packSize,
                        List.of("Your first crop: Wheat", "Growth time: 12 seconds",
                        price + " " + plugin.currencyName(), "Click to purchase"),
                p -> purchaseWhiteSeeds(p, packSize, price));
                button(holder, 31, Material.HAY_BLOCK, "Your first harvest",
                        List.of("Harvest Wheat and sell it", "to earn more Coins."), p -> { });
            }
            case "pets" -> button(holder, 22, Material.BARRIER, "Coming Soon", List.of(), p -> { });
            default -> { }
        }

        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        button(holder, 49, Material.SUNFLOWER, profile.getCoins() + " " + plugin.currencyName(),
                List.of(), p -> openShopCategory(p, category));
        button(holder, 53, Material.BARRIER, "Close", List.of(), Player::closeInventory);
        player.openInventory(inventory);
    }

    private void drawCategoryBar(MenuHolder holder, String active) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
            ItemMeta paneMeta = pane.getItemMeta();
            paneMeta.displayName(Component.text(" ").decoration(TextDecoration.ITALIC, false));
            pane.setItemMeta(paneMeta);
            holder.inventory.setItem(slot, pane);
        }

        categoryButton(holder, CATEGORY_SLOTS[0], Material.WOODEN_HOE, "Hoes", active.equals("hoes"),
                p -> openShopCategory(p, "hoes"));
        categoryButton(holder, CATEGORY_SLOTS[1], Material.WHEAT_SEEDS, "Crops & Seeds", active.equals("crops"),
                p -> openShopCategory(p, "crops"));
        categoryButton(holder, CATEGORY_SLOTS[2], Material.WOLF_SPAWN_EGG, "Pets", active.equals("pets"),
                p -> openShopCategory(p, "pets"));
    }

    private void categoryButton(MenuHolder holder, int slot, Material material, String name,
                                boolean selected, Consumer<Player> action) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, selected ? NamedTextColor.GREEN : NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));
        stack.setItemMeta(meta);
        holder.inventory.setItem(slot, stack);
        holder.actions.put(slot, action);
    }

    private void purchaseWhiteSeeds(Player player, int packSize, int price) {
        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        if (!profile.withdrawCoins(price)) {
            player.sendActionBar(Component.text("Not enough Coins.", NamedTextColor.RED));
            return;
        }

        giveOrDrop(player, plugin.items().createWhiteSeeds(packSize));
        plugin.farmers().save();
        player.sendActionBar(Component.text("-" + price + " Coins", NamedTextColor.GREEN));
        openShopCategory(player, "crops");
    }

    public void openSell(Player player) {
        MenuHolder holder = new MenuHolder("sell");
        Inventory inventory = create(holder, 54, "Wheat Buyer");

        List<SellableCrop> available = new ArrayList<>();
        int totalItems = 0;
        int totalValue = 0;
        for (SellableCrop crop : sellableCrops()) {
            int amount = countItems(player, crop.material());
            if (amount <= 0) continue;
            available.add(crop);
            totalItems += amount;
            totalValue += amount * crop.price();
        }

        for (int i = 0; i < Math.min(available.size(), SELL_SLOTS.length); i++) {
            SellableCrop crop = available.get(i);
            int amount = countItems(player, crop.material());
            ItemStack display = new ItemStack(crop.material(), Math.min(64, amount));
            button(holder, SELL_SLOTS[i], display,
                    crop.displayName() + " x" + amount,
                    List.of(crop.price() + " Coins each", (amount * crop.price()) + " Coins"),
                    p -> { });
        }

        if (totalItems > 0) {
            button(holder, 49, Material.HOPPER, "Sell All",
                    List.of(totalItems + " crops  •  " + totalValue + " Coins"),
                    this::sellAll);
        } else {
            button(holder, 49, Material.GRAY_DYE, "No crops", List.of(),
                    p -> p.sendActionBar(Component.text("No crops to sell.", NamedTextColor.YELLOW)));
        }
        button(holder, 53, Material.BARRIER, "Close", List.of(), Player::closeInventory);
        player.openInventory(inventory);
    }

    private void sellAll(Player player) {
        int totalItems = 0;
        int totalValue = 0;
        for (SellableCrop crop : sellableCrops()) {
            int amount = removeItems(player, crop.material());
            totalItems += amount;
            totalValue += amount * crop.price();
        }

        if (totalItems == 0) {
            player.sendActionBar(Component.text("No crops to sell.", NamedTextColor.YELLOW));
            openSell(player);
            return;
        }

        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        profile.addCoins(totalValue);
        plugin.farmers().save();
        player.sendActionBar(Component.text("+" + totalValue + " " + plugin.currencyName(), NamedTextColor.GREEN));
        openSell(player);
    }

    private List<SellableCrop> sellableCrops() {
        return List.of(
                new SellableCrop(Material.WHEAT, "Wheat", cropPrice("WHEAT", 5))
        );
    }

    private int cropPrice(String key, int fallback) {
        return Math.max(1, plugin.getConfig().getInt("sell.crops." + key, fallback));
    }

    private int countItems(Player player, Material material) {
        int amount = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack != null && stack.getType() == material) amount += stack.getAmount();
        }
        return amount;
    }

    private int removeItems(Player player, Material material) {
        int removed = 0;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack stack = contents[slot];
            if (stack == null || stack.getType() != material) continue;
            removed += stack.getAmount();
            contents[slot] = null;
        }
        player.getInventory().setStorageContents(contents);
        return removed;
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        player.getInventory().addItem(stack).values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }

    private Inventory create(MenuHolder holder, int size, String title) {
        Inventory inventory = Bukkit.createInventory(holder, size, Component.text(title));
        holder.inventory = inventory;
        drawFrame(holder);
        return inventory;
    }


    private void drawFrame(MenuHolder holder) {
        int rows = holder.inventory.getSize() / 9;
        for (int slot = 0; slot < 9; slot++) {
            holder.inventory.setItem(slot, pane(Material.GREEN_STAINED_GLASS_PANE));
            holder.inventory.setItem((rows - 1) * 9 + slot, pane(Material.GRAY_STAINED_GLASS_PANE));
        }
        for (int row = 1; row < rows - 1; row++) {
            holder.inventory.setItem(row * 9, pane(Material.GRAY_STAINED_GLASS_PANE));
            holder.inventory.setItem(row * 9 + 8, pane(Material.GRAY_STAINED_GLASS_PANE));
        }
    }

    private ItemStack pane(Material material) {
        ItemStack pane = new ItemStack(material);
        ItemMeta meta = pane.getItemMeta();
        meta.displayName(Component.text(" ").decoration(TextDecoration.ITALIC, false));
        pane.setItemMeta(meta);
        return pane;
    }

    private void button(MenuHolder holder, int slot, Material material, String name,
                        List<String> loreText, Consumer<Player> action) {
        button(holder, slot, new ItemStack(material), name, loreText, action);
    }

    private void button(MenuHolder holder, int slot, ItemStack stack, String name,
                        List<String> loreText, Consumer<Player> action) {
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        for (String line : loreText) {
            lore.add(Component.text(line, NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
        }
        if (lore.isEmpty()) meta.lore(null);
        else meta.lore(lore);
        stack.setItemMeta(meta);
        holder.inventory.setItem(slot, stack);
        holder.actions.put(slot, action);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;

        Consumer<Player> action = holder.actions.get(event.getRawSlot());
        if (action == null) return;
        try {
            action.accept(player);
        } catch (RuntimeException exception) {
            plugin.diagnostics().error("Farm GUI action failed on page " + holder.page + ".", exception);
            player.sendActionBar(Component.text("Action failed.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    private record SellableCrop(Material material, String displayName, int price) { }

    private static final class MenuHolder implements InventoryHolder {
        private final String page;
        private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
        private Inventory inventory;

        private MenuHolder(String page) {
            this.page = page;
        }

        @Override public Inventory getInventory() {
            return inventory;
        }
    }
}
