package net.dvmn2.chatfixplugin.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.dvmn2.chatfixplugin.ChatManager;
import net.dvmn2.chatfixplugin.Lang;
import net.dvmn2.chatfixplugin.model.SendResult;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Takes over player chat. The event arrives on an async thread, but [item]/[inv] need an inventory
 * snapshot, so every message is handed to the main thread, which also keeps message order intact.
 */
public final class ChatListener implements Listener {

    private final JavaPlugin plugin;
    private final ChatManager chatManager;

    public ChatListener(JavaPlugin plugin, ChatManager chatManager) {
        this.plugin = plugin;
        this.chatManager = chatManager;
    }

    // HIGH: run after other plugins that may change or cancel the message.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        event.setCancelled(true);

        Player sender = event.getPlayer();
        String raw = PlainTextComponentSerializer.plainText().serialize(event.message());
        if (raw.isEmpty()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (sender.isOnline()) {
                report(sender, chatManager.send(sender, raw));
            }
        });
    }

    private static void report(Player sender, SendResult result) {
        switch (result) {
            case LOCAL_DISABLED -> sender.sendMessage(Lang.get(Lang.Key.LOCAL_CHAT_IS_DISABLED, sender));
            case WORLD_DISABLED -> sender.sendMessage(Lang.get(Lang.Key.WORLD_CHAT_IS_DISABLED, sender));
            case GLOBAL_DISABLED -> sender.sendMessage(Lang.get(Lang.Key.GLOBAL_CHAT_IS_DISABLED, sender));
            case DELIVERED, EMPTY, DROPPED -> {
                // Nothing to tell the sender.
            }
        }
    }
}
