package net.dvmn2.chatfixplugin.storage;

import net.dvmn2.chatfixplugin.model.PlayerChatData;

import java.util.Map;
import java.util.UUID;

/**
 * Immutable copy of all stored chat data.
 *
 * @param version monotonically increasing change counter, used to drop stale writes
 * @param players data by player UUID
 * @param pending data of players that have not joined yet, by lower-case name
 */
public record ChatDataSnapshot(
        long version,
        Map<UUID, PlayerChatData> players,
        Map<String, PlayerChatData> pending
) {

    public ChatDataSnapshot {
        players = Map.copyOf(players);
        pending = Map.copyOf(pending);
    }
}
