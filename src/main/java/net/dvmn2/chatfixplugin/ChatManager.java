package net.dvmn2.chatfixplugin;

import io.papermc.paper.chat.ChatRenderer;
import net.dvmn2.chatfixplugin.model.ChatMode;
import net.dvmn2.chatfixplugin.model.ChatProfile;
import net.dvmn2.chatfixplugin.model.ChatRoute;
import net.dvmn2.chatfixplugin.model.PreparedChat;
import net.dvmn2.chatfixplugin.model.SendResult;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Routes chat messages. The mode is chosen by the start of the message:
 * no prefix is local chat, "!" is world chat, "!!" is global chat. Whether a mode is enabled
 * and its radius come from the sender's own profile, falling back to config.yml.
 * Fragments written as {text} are visible only to the sender and to players with
 * {@link Permissions#SEE_HIDDEN}. Players who cannot see the sender (vanish) get nothing.
 * The console receives every message.
 * Nothing is sent from here: the chat event keeps its audience, so only viewers that other plugins left in it
 * can receive the message (ignore lists and mutes keep working), and the result is a renderer for that event.
 * {@link #publicTextOf} is pure and may run on any thread; every other method must be called from the main thread.
 */
public final class ChatManager {

    private static final Pattern HIDDEN_PATTERN = Pattern.compile("\\{([^{}]*)}");
    private static final Pattern MULTI_SPACE_PATTERN = Pattern.compile(" {2,}");

    private static final String DEFAULT_PREFIX = "<player>: ";
    private static final String MESSAGE_TAG = "<message>";

    private final JavaPlugin plugin;
    private final ChatDataManager dataManager;
    private final Supplier<ChatFixSettings> settings;
    private final ChatPlaceholders placeholders;

    public ChatManager(
            JavaPlugin plugin,
            ChatDataManager dataManager,
            Supplier<ChatFixSettings> settings,
            ChatPlaceholders placeholders
    ) {
        this.plugin = plugin;
        this.dataManager = dataManager;
        this.settings = settings;
        this.placeholders = placeholders;
    }

    /**
     * Returns the text other plugins may see for a raw message: without the mode prefix and without {hidden}
     * fragments, or null if there is nothing to route. Pure, so it is safe on the async chat thread.
     */
    public static @Nullable String publicTextOf(String raw) {
        ChatRoute route = ChatRoute.parse(raw);
        return route == null ? null : parseHiddenSegments(route.text()).publicText();
    }

    /**
     * Routes one raw chat message of a player and narrows {@code viewers} to the players who may receive it.
     * Viewers are only ever removed, never added. If the chosen mode is disabled and feedback is off, the whole
     * message (including the leading "!" or "!!") goes to local chat instead.
     *
     * @param viewers the audience of the chat event; modified in place when the message is delivered
     */
    public PreparedChat prepare(Player sender, String raw, Set<Audience> viewers) {
        ChatRoute route = ChatRoute.parse(raw);
        if (route == null) {
            return PreparedChat.rejected(SendResult.EMPTY);
        }
        ChatProfile profile = dataManager.getProfile(sender.getUniqueId(), route.mode());

        if (!isEnabled(route.mode(), profile)) {
            if (settings.get().feedbackEnabled()) {
                return PreparedChat.rejected(disabledResult(route.mode()));
            }
            if (route.mode() == ChatMode.LOCAL) {
                return PreparedChat.rejected(SendResult.DROPPED);
            }
            route = new ChatRoute(ChatMode.LOCAL, raw);
            profile = dataManager.getProfile(sender.getUniqueId(), ChatMode.LOCAL);
            if (!isEnabled(ChatMode.LOCAL, profile)) {
                return PreparedChat.rejected(SendResult.DROPPED);
            }
        }

        return new PreparedChat(SendResult.DELIVERED, route(sender, route, profile, viewers));
    }

    private boolean isEnabled(ChatMode mode, ChatProfile profile) {
        Boolean override = profile.enabled();
        return override != null ? override : settings.get().isEnabled(mode);
    }

    private double radiusOf(ChatMode mode, ChatProfile profile) {
        Double override = profile.radiusBlocks();
        return override != null ? override : settings.get().radiusBlocks(mode);
    }

    private static SendResult disabledResult(ChatMode mode) {
        return switch (mode) {
            case LOCAL -> SendResult.LOCAL_DISABLED;
            case WORLD -> SendResult.WORLD_DISABLED;
            case GLOBAL -> SendResult.GLOBAL_DISABLED;
        };
    }

    private ChatRenderer route(Player sender, ChatRoute route, ChatProfile profile, Set<Audience> viewers) {
        ParsedMessage parsed = parseHiddenSegments(route.text());
        Component publicFormatted = format(sender, profile, parsed.publicText());
        Component adminFormatted = format(sender, profile, parsed.adminText());

        // The snapshot for [item]/[inv] is taken from the admin text, which contains hidden fragments too.
        ChatPlaceholders.Snapshot snapshot = placeholders.capture(sender, parsed.adminText());

        Set<Player> recipients = new HashSet<>(recipients(sender, route.mode(), profile));
        boolean publicEmpty = parsed.publicText().isEmpty();
        viewers.removeIf(viewer -> !keeps(viewer, sender, route.mode(), recipients, publicEmpty));

        return (source, displayName, message, viewer) -> {
            boolean privileged = viewer == sender
                    || (viewer instanceof CommandSender commandSender
                    && commandSender.hasPermission(Permissions.SEE_HIDDEN));
            Component base = privileged ? adminFormatted : publicFormatted;
            CommandSender target = viewer instanceof CommandSender commandSender
                    ? commandSender : plugin.getServer().getConsoleSender();
            return placeholders.apply(base, snapshot, target);
        };
    }

    /**
     * Decides whether a viewer of the chat event keeps the message. The console always does. A player does if they
     * are the sender or a recipient who can see the sender (a vanished sender stays unknown), and, when the message
     * is entirely hidden, only if they may see hidden text. Other audiences (bridges) only get public global text.
     */
    private static boolean keeps(Audience viewer, Player sender, ChatMode mode, Set<Player> recipients,
                                 boolean publicEmpty) {
        if (viewer instanceof ConsoleCommandSender) {
            return true;
        }
        if (viewer instanceof Player player) {
            if (player != sender && !(recipients.contains(player) && player.canSee(sender))) {
                return false;
            }
            return !publicEmpty || player == sender || player.hasPermission(Permissions.SEE_HIDDEN);
        }
        return mode == ChatMode.GLOBAL && !publicEmpty;
    }

    /**
     * Builds "prefix + message + postfix". Prefix and postfix are admin-written MiniMessage;
     * the player's text is inserted as plain text and can never inject formatting.
     * A missing prefix means "Name: ", an empty prefix means no prefix at all.
     */
    private static Component format(Player sender, ChatProfile profile, String text) {
        String prefix = profile.prefix() != null ? profile.prefix() : DEFAULT_PREFIX;
        String postfix = profile.postfix() != null ? profile.postfix() : "";
        return Lang.parse(
                prefix + MESSAGE_TAG + postfix,
                Placeholder.unparsed("player", sender.getName()),
                Placeholder.unparsed("message", text)
        );
    }

    /**
     * LOCAL: players of the sender's world within the radius. WORLD: players of the sender's
     * world (within the radius when it is above 0). GLOBAL: every online player.
     */
    private Collection<? extends Player> recipients(Player sender, ChatMode mode, ChatProfile profile) {
        if (mode == ChatMode.GLOBAL) {
            return plugin.getServer().getOnlinePlayers();
        }
        List<Player> worldPlayers = sender.getWorld().getPlayers();
        double radius = radiusOf(mode, profile);
        if (mode == ChatMode.WORLD && radius <= 0) {
            return worldPlayers;
        }
        double radiusSquared = radius * radius;
        Location origin = sender.getLocation();
        List<Player> result = new ArrayList<>();
        for (Player player : worldPlayers) {
            if (player.getLocation().distanceSquared(origin) <= radiusSquared) {
                result.add(player);
            }
        }
        return result;
    }

    /** The public version has {hidden} fragments removed, the admin version keeps them as they are. */
    private static ParsedMessage parseHiddenSegments(String text) {
        Matcher matcher = HIDDEN_PATTERN.matcher(text);
        StringBuilder publicText = new StringBuilder();
        StringBuilder adminText = new StringBuilder();
        int lastEnd = 0;
        while (matcher.find()) {
            String before = text.substring(lastEnd, matcher.start());
            publicText.append(before);
            adminText.append(before).append('{').append(matcher.group(1)).append('}');
            lastEnd = matcher.end();
        }
        publicText.append(text.substring(lastEnd));
        adminText.append(text.substring(lastEnd));
        return new ParsedMessage(MULTI_SPACE_PATTERN.matcher(publicText).replaceAll(" ").trim(), adminText.toString());
    }

    private record ParsedMessage(String publicText, String adminText) {
    }
}
