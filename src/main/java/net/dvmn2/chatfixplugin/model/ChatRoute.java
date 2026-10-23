package net.dvmn2.chatfixplugin.model;

import org.jetbrains.annotations.Nullable;

/**
 * Chat mode and message text extracted from a raw message.
 *
 * @param mode mode chosen by the leading trigger
 * @param text message text without the trigger
 */
public record ChatRoute(ChatMode mode, String text) {

    private static final String GLOBAL_TRIGGER = "!!";
    private static final String WORLD_TRIGGER = "!";

    /**
     * Parses the trigger of a raw message.
     *
     * @return the route, or {@code null} when the message has no text after the trigger
     */
    public static @Nullable ChatRoute parse(String raw) {
        ChatMode mode;
        String text;
        if (raw.startsWith(GLOBAL_TRIGGER)) {
            mode = ChatMode.GLOBAL;
            text = raw.substring(GLOBAL_TRIGGER.length());
        } else if (raw.startsWith(WORLD_TRIGGER)) {
            mode = ChatMode.WORLD;
            text = raw.substring(WORLD_TRIGGER.length());
        } else {
            mode = ChatMode.LOCAL;
            text = raw;
        }
        text = text.strip();
        return text.isEmpty() ? null : new ChatRoute(mode, text);
    }
}
