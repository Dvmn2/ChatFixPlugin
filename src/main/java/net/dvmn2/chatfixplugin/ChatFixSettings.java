package net.dvmn2.chatfixplugin;

import net.dvmn2.chatfixplugin.model.ChatMode;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Immutable snapshot of the {@code settings} section of config.yml.
 *
 * @param language "auto", "ru" or "en"
 * @param localChatEnabled whether local chat is enabled
 * @param localRadiusBlocks local chat radius in blocks
 * @param worldChatEnabled whether world chat is enabled
 * @param worldRadiusBlocks world chat radius in blocks, 0 means the whole world
 * @param globalChatEnabled whether global chat is enabled
 * @param feedbackEnabled whether players are told that a mode is disabled
 */
public record ChatFixSettings(
        String language,
        boolean localChatEnabled,
        double localRadiusBlocks,
        boolean worldChatEnabled,
        double worldRadiusBlocks,
        boolean globalChatEnabled,
        boolean feedbackEnabled
) {

    public static final String KEY_FEEDBACK_ENABLED = "feedback-enabled";

    private static final String ROOT = "settings.";
    private static final String KEY_LANGUAGE = "language";
    private static final String DEFAULT_LANGUAGE = "auto";
    private static final Set<String> LANGUAGES = Set.of("auto", "ru", "en");
    private static final double DEFAULT_LOCAL_RADIUS_BLOCKS = 15.0;
    private static final double DEFAULT_WORLD_RADIUS_BLOCKS = 0.0;

    /** Returns the full config.yml path of a key inside the settings section. */
    public static String path(String key) {
        return ROOT + key;
    }

    /** Reads and validates the settings; invalid values are logged and replaced by defaults. */
    public static ChatFixSettings parse(ConfigurationSection config, Logger log) {
        return new ChatFixSettings(
                readLanguage(config, log),
                config.getBoolean(path(ChatMode.LOCAL.settingsEnabledKey()), true),
                readRadius(config, log, ChatMode.LOCAL, DEFAULT_LOCAL_RADIUS_BLOCKS),
                config.getBoolean(path(ChatMode.WORLD.settingsEnabledKey()), true),
                readRadius(config, log, ChatMode.WORLD, DEFAULT_WORLD_RADIUS_BLOCKS),
                config.getBoolean(path(ChatMode.GLOBAL.settingsEnabledKey()), true),
                config.getBoolean(path(KEY_FEEDBACK_ENABLED), true)
        );
    }

    public boolean isEnabled(ChatMode mode) {
        return switch (mode) {
            case LOCAL -> localChatEnabled;
            case WORLD -> worldChatEnabled;
            case GLOBAL -> globalChatEnabled;
        };
    }

    /** Returns the configured radius of the mode; global chat has none and returns 0. */
    public double radiusBlocks(ChatMode mode) {
        return switch (mode) {
            case LOCAL -> localRadiusBlocks;
            case WORLD -> worldRadiusBlocks;
            case GLOBAL -> 0.0;
        };
    }

    private static String readLanguage(ConfigurationSection config, Logger log) {
        String raw = config.getString(path(KEY_LANGUAGE), DEFAULT_LANGUAGE).toLowerCase(Locale.ROOT);
        if (!LANGUAGES.contains(raw)) {
            log.warning(path(KEY_LANGUAGE) + " must be one of " + LANGUAGES + ", got \"" + raw
                    + "\"; using \"" + DEFAULT_LANGUAGE + "\"");
            return DEFAULT_LANGUAGE;
        }
        return raw;
    }

    private static double readRadius(ConfigurationSection config, Logger log, ChatMode mode, double fallback) {
        String path = path(mode.settingsRadiusKey());
        double value = config.getDouble(path, fallback);
        if (!Double.isFinite(value) || value < mode.minRadiusBlocks() || value > ChatMode.MAX_RADIUS_BLOCKS) {
            log.warning(path + " must be between " + mode.minRadiusBlocks() + " and " + ChatMode.MAX_RADIUS_BLOCKS
                    + ", got " + value + "; using " + fallback);
            return fallback;
        }
        return value;
    }
}
