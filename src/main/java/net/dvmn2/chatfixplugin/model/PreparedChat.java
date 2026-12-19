package net.dvmn2.chatfixplugin.model;

import io.papermc.paper.chat.ChatRenderer;
import org.jetbrains.annotations.Nullable;

/**
 * A chat message after routing: the renderer to put into the chat event, or the reason why nothing is delivered.
 *
 * @param result   outcome of the routing; {@link SendResult#DELIVERED} exactly when a renderer is present
 * @param renderer renders the message for each viewer, or null if the message must not be delivered
 */
public record PreparedChat(SendResult result, @Nullable ChatRenderer renderer) {

    /** Returns a message that is not delivered. */
    public static PreparedChat rejected(SendResult result) {
        return new PreparedChat(result, null);
    }
}
