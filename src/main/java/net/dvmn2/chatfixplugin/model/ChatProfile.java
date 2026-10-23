package net.dvmn2.chatfixplugin.model;

import org.jetbrains.annotations.Nullable;

/**
 * Per-player overrides for one chat mode. A {@code null} component means
 * "use the default from config.yml (or the built-in prefix)".
 *
 * @param prefix MiniMessage text before the message, {@code null} for the default
 * @param postfix MiniMessage text after the message, {@code null} for none
 * @param enabled whether the player may use the mode, {@code null} for the default
 * @param radiusBlocks radius in blocks, {@code null} for the default
 */
public record ChatProfile(
        @Nullable String prefix,
        @Nullable String postfix,
        @Nullable Boolean enabled,
        @Nullable Double radiusBlocks
) {

    /** Maximum length of a prefix or postfix, in characters. */
    public static final int MAX_FORMAT_LENGTH = 512;

    public static final ChatProfile EMPTY = new ChatProfile(null, null, null, null);

    public boolean isEmpty() {
        return prefix == null && postfix == null && enabled == null && radiusBlocks == null;
    }

    public ChatProfile withPrefix(@Nullable String value) {
        return new ChatProfile(value, postfix, enabled, radiusBlocks);
    }

    public ChatProfile withPostfix(@Nullable String value) {
        return new ChatProfile(prefix, value, enabled, radiusBlocks);
    }

    public ChatProfile withEnabled(@Nullable Boolean value) {
        return new ChatProfile(prefix, postfix, value, radiusBlocks);
    }

    public ChatProfile withRadiusBlocks(@Nullable Double value) {
        return new ChatProfile(prefix, postfix, enabled, value);
    }

    /** Returns a copy where every component set in {@code other} replaces the one of this profile. */
    public ChatProfile overlay(ChatProfile other) {
        return new ChatProfile(
                other.prefix != null ? other.prefix : prefix,
                other.postfix != null ? other.postfix : postfix,
                other.enabled != null ? other.enabled : enabled,
                other.radiusBlocks != null ? other.radiusBlocks : radiusBlocks
        );
    }
}
