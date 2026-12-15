package de.itzrealshiki.farm.listener;

import de.itzrealshiki.farm.FarmSimulatorPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

public final class ProgressionRestrictionListener implements Listener {
    private static final Set<String> BLOCKED_STATIONS = Set.of(
            "CRAFTING_TABLE",
            "ANVIL", "CHIPPED_ANVIL", "DAMAGED_ANVIL",
            "SMITHING_TABLE", "CARTOGRAPHY_TABLE", "STONECUTTER",
            "LOOM", "GRINDSTONE",
            "FURNACE", "BLAST_FURNACE", "SMOKER",
            "CRAFTER"
    );

    private static final Set<String> BLOCKED_MENUS = Set.of(
            "WORKBENCH", "ANVIL", "SMITHING", "CARTOGRAPHY",
            "STONECUTTER", "LOOM", "GRINDSTONE",
            "FURNACE", "BLAST_FURNACE", "SMOKER", "CRAFTER"
    );

    private final FarmSimulatorPlugin plugin;

    public ProgressionRestrictionListener(FarmSimulatorPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * The player's normal inventory remains open, but the four 2x2 input slots
     * are read-only and the result slot cannot be used. Existing items can still
     * be picked out of an input slot so they are not trapped there.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInventoryCraftingClick(InventoryClickEvent event) {
        if (event.getView().getType() != InventoryType.CRAFTING) return;

        int rawSlot = event.getRawSlot();
        // The personal crafting view uses raw slots 0 (result) and 1-4 (inputs).
        // Keep this range explicit so the rest of the player's inventory is unaffected.
        if (rawSlot < 0 || rawSlot > 4) return;

        // Slot 0 is the result. Slots 1-4 are the personal 2x2 input grid.
        if (rawSlot == 0) {
            event.setCancelled(true);
            return;
        }

        ItemStack cursor = event.getCursor();
        boolean cursorHasItem = cursor != null && !cursor.getType().isAir();
        String click = event.getClick().name();

        // Allow taking a previously inserted item out with an empty cursor.
        // Never allow placing, swapping or hotkeying items into the 2x2 grid.
        if (cursorHasItem || !(click.equals("LEFT") || click.equals("RIGHT"))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInventoryCraftingDrag(InventoryDragEvent event) {
        if (event.getView().getType() != InventoryType.CRAFTING) return;

        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot >= 0 && rawSlot <= 4) {
                // Dragging into any personal crafting slot or the result is blocked.
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        event.getInventory().setResult(new ItemStack(Material.AIR));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player player) {
            tellNoCrafting(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpenManufacturingMenu(InventoryOpenEvent event) {
        String type = event.getView().getType().name();
        if (!BLOCKED_MENUS.contains(type)) return;

        event.setCancelled(true);
        if (event.getPlayer() instanceof Player player) {
            tellNoCrafting(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onUseManufacturingStation(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;

        String blockName = event.getClickedBlock().getType().name();
        if (!BLOCKED_STATIONS.contains(blockName)) return;

        event.setCancelled(true);
        tellNoCrafting(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlaceManufacturingStation(BlockPlaceEvent event) {
        String blockName = event.getBlockPlaced().getType().name();
        if (!BLOCKED_STATIONS.contains(blockName)) return;

        event.setCancelled(true);
        tellNoCrafting(event.getPlayer());
    }

    private void tellNoCrafting(Player player) {
        player.sendActionBar(Component.text(
                "Crafting and workstations are disabled. Focus on farming!",
                NamedTextColor.YELLOW));
    }
}
