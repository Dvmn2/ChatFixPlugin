package net.dvmn2.chatfixplugin.listener;

import net.dvmn2.chatfixplugin.ChatDataManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Remembers player names so offline players can be configured and pending settings applied. */
public final class JoinListener implements Listener {

    private final ChatDataManager dataManager;

    public JoinListener(ChatDataManager dataManager) {
        this.dataManager = dataManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        dataManager.registerName(player.getUniqueId(), player.getName());
    }
}
