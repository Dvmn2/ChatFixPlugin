package net.dvmn2.chatfixplugin;

import net.dvmn2.chatfixplugin.gui.InventoryPreview;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Chat keywords:
 * <ul>
 *   <li>{@code [item]} - the item in the sender's main hand, with the usual item tooltip;</li>
 *   <li>{@code [inv]} - a clickable label that opens a read-only snapshot of the sender's inventory.</li>
 * </ul>
 * The snapshot is taken once per message on the main thread ({@link #capture}); components are
 * built per recipient ({@link #apply}) so hover texts use the recipient's language.
 */
public final class ChatPlaceholders {

    private static final Pattern ITEM_PATTERN = Pattern.compile("\\[item]", Pattern.CASE_INSENSITIVE);
    private static final Pattern INV_PATTERN = Pattern.compile("\\[inv]", Pattern.CASE_INSENSITIVE);

    /** How long after sending a message its [inv] label stays clickable. */
    private static final Duration INV_LINK_LIFETIME = Duration.ofMinutes(30);

    /**
     * Data captured once per message.
     *
     * @param senderName sender's name
     * @param itemEnabled whether [item] must be replaced
     * @param item copy of the main hand item, {@code null} for an empty hand
     * @param invClick click event of the [inv] label, {@code null} when [inv] must not be replaced
     */
    public record Snapshot(
            String senderName,
            boolean itemEnabled,
            @Nullable ItemStack item,
            @Nullable ClickEvent invClick
    ) {
    }

    /**
     * Captures the sender's data if the text uses a keyword the sender may use. Main thread only.
     *
     * @return the snapshot, or {@code null} when there is nothing to replace
     */
    public @Nullable Snapshot capture(Player sender, String text) {
        boolean wantsItem = sender.hasPermission(Permissions.ITEM) && ITEM_PATTERN.matcher(text).find();
        boolean wantsInv = sender.hasPermission(Permissions.INV) && INV_PATTERN.matcher(text).find();
        if (!wantsItem && !wantsInv) {
            return null;
        }

        ItemStack held = null;
        if (wantsItem) {
            ItemStack inHand = sender.getInventory().getItemInMainHand();
            held = inHand.isEmpty() ? null : inHand.clone();
        }
        ClickEvent invClick = null;
        if (wantsInv) {
            invClick = createInventoryLink(sender.getName(), InventoryPreview.capture(sender));
        }
        return new Snapshot(sender.getName(), wantsItem, held, invClick);
    }

    /** Replaces [item] and [inv] in the message for one recipient. */
    public Component apply(Component message, @Nullable Snapshot snapshot, CommandSender viewer) {
        if (snapshot == null) {
            return message;
        }
        Component result = message;
        if (snapshot.itemEnabled()) {
            result = result.replaceText(replacement(ITEM_PATTERN, itemComponent(snapshot, viewer)));
        }
        if (snapshot.invClick() != null) {
            result = result.replaceText(replacement(INV_PATTERN, inventoryComponent(snapshot, viewer)));
        }
        return result;
    }

    private static TextReplacementConfig replacement(Pattern pattern, Component with) {
        return TextReplacementConfig.builder()
                .match(pattern)
                .replacement(with)
                .build();
    }

    private static Component itemComponent(Snapshot snapshot, CommandSender viewer) {
        ItemStack item = snapshot.item();
        if (item == null) {
            return Lang.get(Lang.Key.EMPTY_HAND, viewer);
        }
        // displayName() is "[Name]" in the rarity color; the hover event is the standard item tooltip.
        return item.displayName().hoverEvent(item.asHoverEvent());
    }

    private static Component inventoryComponent(Snapshot snapshot, CommandSender viewer) {
        return Lang.get(Lang.Key.INV_LABEL, viewer, Placeholder.unparsed("player", snapshot.senderName()))
                .hoverEvent(HoverEvent.showText(Lang.get(Lang.Key.INV_HOVER, viewer)))
                .clickEvent(snapshot.invClick());
    }

    private static ClickEvent createInventoryLink(String ownerName, ItemStack[] contents) {
        return ClickEvent.callback(
                audience -> {
                    if (audience instanceof Player viewer) {
                        InventoryPreview.open(viewer, ownerName, contents);
                    }
                },
                ClickCallback.Options.builder()
                        .uses(ClickCallback.UNLIMITED_USES) // every recipient of the message may click
                        .lifetime(INV_LINK_LIFETIME)
                        .build()
        );
    }
}
