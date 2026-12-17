package net.dvmn2.chatfixplugin;

import net.dvmn2.chatfixplugin.model.ChatMode;
import net.dvmn2.chatfixplugin.model.ChatProfile;
import net.dvmn2.chatfixplugin.model.ChatRoute;
import net.dvmn2.chatfixplugin.model.SendResult;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Routes and delivers chat messages. The mode is chosen by the start of the message:
 * no prefix is local chat, "!" is world chat, "!!" is global chat. Whether a mode is enabled
 * and its radius come from the sender's own profile, falling back to config.yml.
 * Fragments written as {text} are visible only to the sender and to players with
 * {@link Permissions#SEE_HIDDEN}. Players who cannot see the sender (vanish) get nothing.
 * The console receives every message.
 * All methods must be called from the main thread.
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
     * Handles one raw chat message of a player.
     * If the chosen mode is disabled and feedback is off, the whole message (including the
     * leading "!" or "!!") goes to local chat instead.
     */
    public SendResult send(Player sender, String raw) {
        ChatRoute route = ChatRoute.parse(raw);
        if (route == null) {
            return SendResult.EMPTY;
        }
        ChatProfile profile = dataManager.getProfile(sender.getUniqueId(), route.mode());

        if (!isEnabled(route.mode(), profile)) {
            if (settings.get().feedbackEnabled()) {
                return disabledResult(route.mode());
            }
            if (route.mode() == ChatMode.LOCAL) {
                return SendResult.DROPPED;
            }
            route = new ChatRoute(ChatMode.LOCAL, raw);
            profile = dataManager.getProfile(sender.getUniqueId(), ChatMode.LOCAL);
            if (!isEnabled(ChatMode.LOCAL, profile)) {
                return SendResult.DROPPED;
            }
        }

        deliver(sender, route, profile);
        return SendResult.DELIVERED;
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

    private void deliver(Player sender, ChatRoute route, ChatProfile profile) {
        ParsedMessage parsed = parseHiddenSegments(route.text());
        Component publicFormatted = format(sender, profile, parsed.publicText());
        Component adminFormatted = format(sender, profile, parsed.adminText());

        // The snapshot for [item]/[inv] is taken from the admin text, which contains hidden fragments too.
        ChatPlaceholders.Snapshot snapshot = placeholders.capture(sender, parsed.adminText());

        ConsoleCommandSender console = plugin.getServer().getConsoleSender();
        console.sendMessage(placeholders.apply(adminFormatted, snapshot, console));

        for (Player viewer : recipients(sender, route.mode(), profile)) {
            // A vanished sender must stay unknown to players who cannot see them.
            if (!viewer.canSee(sender)) {
                continue;
            }
            if (viewer == sender || viewer.hasPermission(Permissions.SEE_HIDDEN)) {
                viewer.sendMessage(placeholders.apply(adminFormatted, snapshot, viewer));
            } else if (!parsed.publicText().isEmpty()) {
                viewer.sendMessage(placeholders.apply(publicFormatted, snapshot, viewer));
            }
        }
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
