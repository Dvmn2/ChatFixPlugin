package net.dvmn2.chatfixplugin.gui;

import net.dvmn2.chatfixplugin.Lang;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.Nullable;

/**
 * Captures a player's inventory and shows the copy in a read-only 6-row window.
 *
 * <pre>
 * row 1: boots | leggings | chestplate | helmet | - | offhand | - | - | -
 * row 2: filler
 * rows 3-5: main inventory
 * row 6: hotbar
 * </pre>
 */
public final class InventoryPreview {

    private static final int WINDOW_SIZE = 54;
    private static final int SLOT_BOOTS = 0;
    private static final int SLOT_LEGGINGS = 1;
    private static final int SLOT_CHESTPLATE = 2;
    private static final int SLOT_HELMET = 3;
    private static final int SLOT_OFFHAND = 5;
    private static final int[] TOP_ROW_FILLERS = {4, 6, 7, 8};
    private static final int SEPARATOR_ROW_START = 9;
    private static final int SEPARATOR_ROW_END = 18; // exclusive
    private static final int MAIN_WINDOW_OFFSET = 9; // player slot 9 -> window slot 18
    private static final int HOTBAR_WINDOW_START = 45; // player slot 0 -> window slot 45

    private InventoryPreview() {
    }

    /** Copies the player's inventory into the window layout. Main thread only. */
    public static ItemStack[] capture(Player owner) {
        PlayerInventory inventory = owner.getInventory();
        ItemStack[] slots = new ItemStack[WINDOW_SIZE];
        ItemStack filler = createFiller();

        slots[SLOT_BOOTS] = copyOrNull(inventory.getBoots());
        slots[SLOT_LEGGINGS] = copyOrNull(inventory.getLeggings());
        slots[SLOT_CHESTPLATE] = copyOrNull(inventory.getChestplate());
        slots[SLOT_HELMET] = copyOrNull(inventory.getHelmet());
        slots[SLOT_OFFHAND] = copyOrNull(inventory.getItemInOffHand());

        for (int slot : TOP_ROW_FILLERS) {
            slots[slot] = filler;
        }
        for (int slot = SEPARATOR_ROW_START; slot < SEPARATOR_ROW_END; slot++) {
            slots[slot] = filler;
        }
        for (int i = 9; i <= 35; i++) {
            slots[i + MAIN_WINDOW_OFFSET] = copyOrNull(inventory.getItem(i));
        }
        for (int i = 0; i <= 8; i++) {
            slots[HOTBAR_WINDOW_START + i] = copyOrNull(inventory.getItem(i));
        }
        return slots;
    }

    /** Opens the preview window for the viewer. */
    public static void open(Player viewer, String ownerName, ItemStack[] contents) {
        InventoryPreviewHolder holder = new InventoryPreviewHolder();
        Component title = Lang.get(Lang.Key.INV_TITLE, viewer, Placeholder.unparsed("player", ownerName));
        Inventory inventory = viewer.getServer().createInventory(holder, WINDOW_SIZE, title);
        holder.setInventory(inventory);
        render(inventory, contents);
        viewer.openInventory(inventory);
    }

    /** Fills the window from a captured layout. */
    public static void render(Inventory inventory, ItemStack[] contents) {
        inventory.setContents(contents);
    }

    private static @Nullable ItemStack copyOrNull(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item.clone();
    }

    private static ItemStack createFiller() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        pane.editMeta(meta -> meta.displayName(Component.space()));
        return pane;
    }
}
