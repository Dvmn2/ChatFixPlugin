package net.dvmn2.chatfixplugin;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Owns the current {@link ChatFixSettings} snapshot and keeps it in sync with config.yml.
 */
public final class SettingsManager {

    private final JavaPlugin plugin;
    private volatile ChatFixSettings settings;

    public SettingsManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.settings = ChatFixSettings.parse(plugin.getConfig(), plugin.getLogger());
        Lang.setLanguage(settings.language());
    }

    public ChatFixSettings get() {
        return settings;
    }

    /** Re-reads config.yml from disk and publishes a new snapshot. Main thread only. */
    public void reload() {
        plugin.reloadConfig();
        settings = ChatFixSettings.parse(plugin.getConfig(), plugin.getLogger());
        Lang.setLanguage(settings.language());
    }

    /**
     * Writes one key of the settings section to config.yml and publishes a new snapshot.
     * Main thread only.
     */
    public void update(String key, Object value) {
        plugin.getConfig().set(ChatFixSettings.path(key), value);
        plugin.saveConfig();
        settings = ChatFixSettings.parse(plugin.getConfig(), plugin.getLogger());
    }
}
