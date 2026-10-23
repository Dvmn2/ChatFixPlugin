package net.dvmn2.chatfixplugin;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.dvmn2.chatfixplugin.command.ChatFixCommand;
import net.dvmn2.chatfixplugin.gui.InventoryPreviewListener;
import net.dvmn2.chatfixplugin.listener.ChatListener;
import net.dvmn2.chatfixplugin.listener.JoinListener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

/**
 * Entry point: wires the components together and manages the plugin lifecycle.
 */
public final class ChatFixPlugin extends JavaPlugin {

    private @Nullable SettingsManager settingsManager;
    private @Nullable ChatDataManager dataManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        SettingsManager settings = new SettingsManager(this);
        settingsManager = settings;

        ChatDataManager data = new ChatDataManager(this);
        data.load();
        dataManager = data;

        ChatPlaceholders placeholders = new ChatPlaceholders();
        ChatManager chatManager = new ChatManager(this, data, settings::get, placeholders);

        getServer().getPluginManager().registerEvents(new ChatListener(this, chatManager), this);
        getServer().getPluginManager().registerEvents(new JoinListener(data), this);
        getServer().getPluginManager().registerEvents(new InventoryPreviewListener(), this);

        ChatFixCommand command = new ChatFixCommand(this, settings, data);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(command.build(), "Manage chat modes, formats and radii"));

        data.start();
        getLogger().info("Enabled " + getPluginMeta().getName() + " v" + getPluginMeta().getVersion()
                + ": " + data.playerCount() + " player(s), " + data.pendingCount() + " pending entries loaded");
    }

    @Override
    public void onDisable() {
        if (dataManager != null) {
            dataManager.shutdown();
        }
    }

    /** Re-reads config.yml and applies it. Main thread only. */
    public void reloadAll() {
        if (settingsManager != null) {
            settingsManager.reload();
        }
    }
}
