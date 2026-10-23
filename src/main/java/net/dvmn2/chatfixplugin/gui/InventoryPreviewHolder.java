package net.dvmn2.chatfixplugin.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/** Marks an inventory as a read-only inventory preview window. */
public final class InventoryPreviewHolder implements InventoryHolder {

    private @Nullable Inventory inventory;

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return Objects.requireNonNull(inventory, "inventory is not created yet");
    }
}
