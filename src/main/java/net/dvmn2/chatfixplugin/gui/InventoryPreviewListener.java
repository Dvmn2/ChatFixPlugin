package net.dvmn2.chatfixplugin.gui;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

/** Makes inventory preview windows read-only. */
public final class InventoryPreviewListener implements Listener {

    // Cancel every click (including shift-clicks from the viewer's own inventory) and every drag.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (isPreview(event.getView().getTopInventory())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (isPreview(event.getView().getTopInventory())) {
            event.setCancelled(true);
        }
    }

    private static boolean isPreview(Inventory top) {
        return top.getHolder(false) instanceof InventoryPreviewHolder;
    }
}
