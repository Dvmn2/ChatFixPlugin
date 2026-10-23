package net.dvmn2.chatfixplugin.model;

import org.jetbrains.annotations.Nullable;

/**
 * Chat mode a message is sent to. Also the vocabulary for command literals,
 * data file keys and settings keys of the mode.
 */
public enum ChatMode {
    LOCAL("local", true, 1.0),
    WORLD("world", true, 0.0),
    GLOBAL("global", false, 0.0);

    /** Upper bound for any configurable radius, in blocks. */
    public static final double MAX_RADIUS_BLOCKS = 1_000_000.0;

    private final String key;
    private final boolean hasRadius;
    private final double minRadiusBlocks;

    ChatMode(String key, boolean hasRadius, double minRadiusBlocks) {
        this.key = key;
        this.hasRadius = hasRadius;
        this.minRadiusBlocks = minRadiusBlocks;
    }

    public String key() {
        return key;
    }

    public boolean hasRadius() {
        return hasRadius;
    }

    public double minRadiusBlocks() {
        return minRadiusBlocks;
    }

    /** Key of the "mode enabled" flag inside the settings section of config.yml. */
    public String settingsEnabledKey() {
        return key + "-chat-enabled";
    }

    /** Key of the radius inside the settings section of config.yml. */
    public String settingsRadiusKey() {
        return key + "-radius-blocks";
    }

    public static @Nullable ChatMode fromKey(String key) {
        for (ChatMode mode : values()) {
            if (mode.key.equalsIgnoreCase(key)) {
                return mode;
            }
        }
        return null;
    }
}
