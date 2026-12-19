package net.dvmn2.chatfixplugin.listener;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.event.player.ChatEvent;
import net.dvmn2.chatfixplugin.ChatManager;
import net.dvmn2.chatfixplugin.Lang;
import net.dvmn2.chatfixplugin.model.PreparedChat;
import net.dvmn2.chatfixplugin.model.SendResult;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Routes and formats player chat without taking the event away from other plugins. Paper fires an async chat
 * event and, if anybody listens to it, a synchronous one with the same state. The async handler only cleans the
 * text, which is pure work: the mode prefix and {hidden} fragments are removed before later listeners (log or
 * bridge plugins) see the message. The synchronous handler runs on the main thread, where it may read players and
 * their inventories: it narrows the viewers the event already has and installs the renderer. The event is
 * cancelled only when the message is not delivered at all.
 */
public final class ChatListener implements Listener {

    private final ChatManager chatManager;

    public ChatListener(ChatManager chatManager) {
        this.chatManager = chatManager;
    }

    // HIGH: after plugins that rewrite or cancel the message, before the ones that only observe it.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        String raw = PlainTextComponentSerializer.plainText().serialize(event.message());
        String publicText = ChatManager.publicTextOf(raw);
        if (publicText == null) {
            return;
        }
        event.message(Component.text(publicText));
        event.renderer(new RawCarrier(raw));
    }

    // HIGH: other plugins have already changed the viewers; the result is only ever a subset of them.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(ChatEvent event) {
        Player sender = event.getPlayer();
        String raw = event.renderer() instanceof RawCarrier carrier
                ? carrier.raw()
                : PlainTextComponentSerializer.plainText().serialize(event.message());
        PreparedChat prepared = chatManager.prepare(sender, raw, event.viewers());
        ChatRenderer renderer = prepared.renderer();
        if (renderer == null) {
            event.setCancelled(true);
            report(sender, prepared.result());
            return;
        }
        event.renderer(renderer);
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

    /**
     * Carries the original text from the async to the synchronous handler. It is only a placeholder: the
     * synchronous handler replaces it, and if that never happens the message still reads as "name: text".
     */
    private record RawCarrier(String raw) implements ChatRenderer {

        @Override
        public Component render(Player source, Component sourceDisplayName, Component message, Audience viewer) {
            return sourceDisplayName.append(Component.text(": ")).append(message);
        }
    }
}
