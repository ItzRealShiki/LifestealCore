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
    private final FarmSimulatorPlugin plugin;

    public FarmGuiManager(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    public void openTutorial(Player player) {
        MenuHolder holder = new MenuHolder("tutorial");
        Inventory inventory = create(holder, 27, "Your First Farm");

        button(holder, 10, Material.DIRT, "1. Your 5x5 field", List.of(
                "You received a personal 5x5 Dirt plot.",
                "There are 25 blocks to prepare."
        ), playerIn -> playerIn.sendMessage(Component.text(
                "Your plot is 5x5 blocks. Use your Wooden Hoe on every Dirt block.",
                NamedTextColor.YELLOW)));

        button(holder, 12, plugin.items().createStarterHoe(), "2. Prepare the soil", List.of(
                "Your Wooden Hoe never breaks.",
                "Right-click Dirt to till exactly one block.",
                "No area mining or automatic 3x3 tilling."
        ), playerIn -> playerIn.sendMessage(Component.text(
                "Use the Wooden Hoe on each Dirt block. One click changes one block into Farmland.",
                NamedTextColor.GREEN)));

        button(holder, 14, plugin.items().createWhiteSeeds(5), "3. Buy White Seeds", List.of(
                "Visit the Farmer's Shop NPC.",
                "One purchase gives 5 White Seeds.",
                "A pack costs " + plugin.seedPackPrice() + " Coins."
        ), this::openShop);

        button(holder, 16, Material.WHEAT, "4. Harvest and sell", List.of(
                "Plant White Seeds on Farmland.",
                "Wait until the wheat is fully grown.",
                "Sell harvested Wheat to the Crop Buyer NPC."
        ), playerIn -> playerIn.sendMessage(Component.text(
                "When wheat is fully grown, break it on your plot and sell it at the Crop Buyer.",
                NamedTextColor.GOLD)));

        button(holder, 22, Material.EMERALD, "Let's get farming!", List.of(
                "Your current balance: " + plugin.farmers().getOrCreate(player.getUniqueId()).getCoins() + " Coins",
                "Visit the Shop or start preparing your field."
        ), Player::closeInventory);

        player.openInventory(inventory);
    }

    public void openShop(Player player) {
        MenuHolder holder = new MenuHolder("shop");
        Inventory inventory = create(holder, 27, "Farmer's Shop");
        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());

        button(holder, 10, Material.WOODEN_HOE, "Hoes", List.of(
                "Tools for preparing your field.",
                "Your starter Wooden Hoe is already unlocked."
        ), this::openHoes);

        button(holder, 13, Material.WHEAT_SEEDS, "Crops & Seeds", List.of(
                "Browse seeds for your farm.",
                "Current balance: " + profile.getCoins() + " Coins"
        ), this::openCrops);

        button(holder, 16, Material.WOLF_SPAWN_EGG, "Pets", List.of(
                "Animal companions and helpers.",
                "More content is coming soon."
        ), this::openPets);

        button(holder, 22, Material.BARRIER, "Close", List.of("Close the shop"), Player::closeInventory);
        player.openInventory(inventory);
    }

    private void openHoes(Player player) {
        MenuHolder holder = new MenuHolder("hoes");
        Inventory inventory = create(holder, 27, "Shop - Hoes");
        button(holder, 13, plugin.items().createStarterHoe(), "Wooden Hoe", List.of(
                "UNBREAKABLE",
                "Starter tool",
                "You already own this hoe.",
                "Future hoe upgrades will be added here."
        ), playerIn -> playerIn.sendMessage(Component.text(
                "The Wooden Hoe is already in your starter kit and never loses durability.",
                NamedTextColor.GREEN)));
        backButton(holder, 22, this::openShop);
        player.openInventory(inventory);
    }

    private void openCrops(Player player) {
        MenuHolder holder = new MenuHolder("crops");
        Inventory inventory = create(holder, 27, "Shop - Crops & Seeds");
        int packSize = plugin.seedPackSize();
        int price = plugin.seedPackPrice();
        button(holder, 13, plugin.items().createWhiteSeeds(packSize), "White Seeds x" + packSize, List.of(
                "Basic crop seed",
                "Pack size: " + packSize,
                "Price: " + price + " Coins",
                "Click to purchase."
        ), playerIn -> {
            FarmerProfile profile = plugin.farmers().getOrCreate(playerIn.getUniqueId());
            if (!profile.withdrawCoins(price)) {
                playerIn.sendMessage(Component.text(
                        "You need " + price + " Coins. Your balance is " + profile.getCoins() + ".",
                        NamedTextColor.RED));
                return;
            }

            giveOrDrop(playerIn, plugin.items().createWhiteSeeds(packSize));
            plugin.farmers().save();
            playerIn.sendMessage(Component.text(
                    "Purchased " + packSize + " White Seeds for " + price + " Coins. Balance: "
                            + profile.getCoins() + " Coins.",
                    NamedTextColor.GREEN));
            openCrops(playerIn);
        });
        backButton(holder, 22, this::openShop);
        player.openInventory(inventory);
    }

    private void openPets(Player player) {
        MenuHolder holder = new MenuHolder("pets");
        Inventory inventory = create(holder, 27, "Shop - Pets");
        button(holder, 13, Material.BARRIER, "Coming Soon", List.of(
                "Pets are not part of the first farming stage.",
                "They will be added in a later update."
        ), playerIn -> playerIn.sendMessage(Component.text(
                "Pets are planned for a future update.",
                NamedTextColor.YELLOW)));
        backButton(holder, 22, this::openShop);
        player.openInventory(inventory);
    }

    public void openSell(Player player) {
        MenuHolder holder = new MenuHolder("sell");
        Inventory inventory = create(holder, 27, "Crop Buyer");
        int wheatCount = countItems(player, Material.WHEAT);
        int price = plugin.wheatSellPrice();
        button(holder, 13, Material.WHEAT, "Sell Wheat", List.of(
                "In your inventory: " + wheatCount,
                "Price per Wheat: " + price + " Coins",
                "Click to sell all Wheat."
        ), this::sellWheat);
        button(holder, 22, Material.BARRIER, "Close", List.of("Close the selling menu"), Player::closeInventory);
        player.openInventory(inventory);
    }

    private void sellWheat(Player player) {
        int amount = removeItems(player, Material.WHEAT);
        if (amount <= 0) {
            player.sendMessage(Component.text("You do not have any Wheat to sell.", NamedTextColor.RED));
            openSell(player);
            return;
        }

        int earned = amount * plugin.wheatSellPrice();
        FarmerProfile profile = plugin.farmers().getOrCreate(player.getUniqueId());
        profile.addCoins(earned);
        plugin.farmers().save();
        player.sendMessage(Component.text(
                "Sold " + amount + " Wheat for " + earned + " Coins. Balance: "
                        + profile.getCoins() + " Coins.",
                NamedTextColor.GREEN));
        openSell(player);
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
        return inventory;
    }

    private void backButton(MenuHolder holder, int slot, Consumer<Player> action) {
        button(holder, slot, Material.ARROW, "Back", List.of("Return to the shop categories"), action);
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
        meta.lore(lore);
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
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Farm GUI action failed on page " + holder.page + ".", exception);
            player.sendMessage(Component.text("That action failed. Please tell an administrator.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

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
