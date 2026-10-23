package net.dvmn2.chatfixplugin.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.dvmn2.chatfixplugin.ChatDataManager;
import net.dvmn2.chatfixplugin.ChatFixPlugin;
import net.dvmn2.chatfixplugin.ChatFixSettings;
import net.dvmn2.chatfixplugin.Lang;
import net.dvmn2.chatfixplugin.Permissions;
import net.dvmn2.chatfixplugin.SettingsManager;
import net.dvmn2.chatfixplugin.model.ChatMode;
import net.dvmn2.chatfixplugin.model.ChatProfile;
import net.dvmn2.chatfixplugin.util.PlayerNames;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;

/**
 * The {@code /chatfix} command.
 *
 * <pre>
 * /chatfix reload
 * /chatfix set &lt;players&gt; &lt;local|world|global&gt; &lt;prefix|postfix|enabled|radius&gt; &lt;value&gt;
 * /chatfix offline &lt;name&gt; &lt;local|world|global&gt; &lt;prefix|postfix|enabled|radius&gt; &lt;value&gt;
 * /chatfix localradius|worldradius &lt;blocks&gt;
 * /chatfix localchat|worldchat|globalchat|feedback &lt;on|off&gt;
 * </pre>
 *
 * Prefix and postfix are MiniMessage; wrap them in quotes when they contain spaces.
 * The value {@code default} removes a player's override. {@code radius} exists only for local and world.
 */
public final class ChatFixCommand {

    /** Player parameter that can be changed with set/offline. */
    public enum Param {
        PREFIX("prefix"),
        POSTFIX("postfix"),
        ENABLED("enabled"),
        RADIUS("radius");

        private final String key;

        Param(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public boolean isAvailableFor(ChatMode mode) {
            return this != RADIUS || mode.hasRadius();
        }
    }

    private static final String ARG_TARGETS = "targets";
    private static final String ARG_TARGET = "target";
    private static final String ARG_VALUE = "value";
    private static final String ARG_BLOCKS = "blocks";
    private static final String DEFAULT_VALUE = "default";

    private final ChatFixPlugin plugin;
    private final SettingsManager settings;
    private final ChatDataManager dataManager;

    public ChatFixCommand(ChatFixPlugin plugin, SettingsManager settings, ChatDataManager dataManager) {
        this.plugin = plugin;
        this.settings = settings;
        this.dataManager = dataManager;
    }

    public LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("chatfix")
                .requires(source -> source.getSender().hasPermission(Permissions.ADMIN)
                        || source.getSender().hasPermission(Permissions.RELOAD))
                .then(Commands.literal("reload")
                        .requires(source -> source.getSender().hasPermission(Permissions.RELOAD))
                        .executes(this::runReload))
                .then(profileNode("set",
                        Commands.argument(ARG_TARGETS, ArgumentTypes.players()), this::runSet))
                .then(profileNode("offline",
                        Commands.argument(ARG_TARGET, StringArgumentType.word()).suggests(this::suggestKnownNames),
                        this::runOffline))
                .then(radiusNode("localradius", ChatMode.LOCAL, Lang.Key.LOCAL_RADIUS_SET))
                .then(radiusNode("worldradius", ChatMode.WORLD, Lang.Key.WORLD_RADIUS_SET))
                .then(toggleNode("localchat", ChatMode.LOCAL.settingsEnabledKey(),
                        Lang.Key.LOCAL_CHAT_ENABLED, Lang.Key.LOCAL_CHAT_DISABLED))
                .then(toggleNode("worldchat", ChatMode.WORLD.settingsEnabledKey(),
                        Lang.Key.WORLD_CHAT_ENABLED, Lang.Key.WORLD_CHAT_DISABLED))
                .then(toggleNode("globalchat", ChatMode.GLOBAL.settingsEnabledKey(),
                        Lang.Key.GLOBAL_CHAT_ENABLED, Lang.Key.GLOBAL_CHAT_DISABLED))
                .then(toggleNode("feedback", ChatFixSettings.KEY_FEEDBACK_ENABLED,
                        Lang.Key.FEEDBACK_ENABLED, Lang.Key.FEEDBACK_DISABLED))
                .build();
    }

    // ---- tree builders ----

    /** Builds {@code <name> <target> <mode> <param> <value>} with literals for mode and param. */
    private LiteralArgumentBuilder<CommandSourceStack> profileNode(
            String name,
            RequiredArgumentBuilder<CommandSourceStack, ?> target,
            ProfileExecutor executor
    ) {
        for (ChatMode mode : ChatMode.values()) {
            LiteralArgumentBuilder<CommandSourceStack> modeNode = Commands.literal(mode.key());
            for (Param param : Param.values()) {
                if (!param.isAvailableFor(mode)) {
                    continue;
                }
                modeNode.then(Commands.literal(param.key())
                        .then(Commands.argument(ARG_VALUE, StringArgumentType.string())
                                .suggests((ctx, builder) -> suggestValues(param, builder))
                                .executes(ctx -> executor.run(ctx, mode, param))));
            }
            target.then(modeNode);
        }
        return Commands.literal(name)
                .requires(ChatFixCommand::isAdmin)
                .then(target);
    }

    private LiteralArgumentBuilder<CommandSourceStack> radiusNode(String name, ChatMode mode, Lang.Key messageKey) {
        return Commands.literal(name)
                .requires(ChatFixCommand::isAdmin)
                .then(Commands.argument(ARG_BLOCKS,
                                DoubleArgumentType.doubleArg(mode.minRadiusBlocks(), ChatMode.MAX_RADIUS_BLOCKS))
                        .executes(ctx -> {
                            CommandSender sender = ctx.getSource().getSender();
                            double blocks = DoubleArgumentType.getDouble(ctx, ARG_BLOCKS);
                            settings.update(mode.settingsRadiusKey(), blocks);
                            sender.sendMessage(Lang.get(messageKey, sender,
                                    Placeholder.unparsed("value", formatBlocks(blocks))));
                            return Command.SINGLE_SUCCESS;
                        }));
    }

    private LiteralArgumentBuilder<CommandSourceStack> toggleNode(
            String name, String settingKey, Lang.Key onKey, Lang.Key offKey
    ) {
        return Commands.literal(name)
                .requires(ChatFixCommand::isAdmin)
                .then(Commands.literal("on").executes(ctx -> runToggle(ctx, settingKey, true, onKey)))
                .then(Commands.literal("off").executes(ctx -> runToggle(ctx, settingKey, false, offKey)));
    }

    // ---- executors ----

    private int runReload(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        plugin.reloadAll();
        sender.sendMessage(Lang.get(Lang.Key.RELOADED, sender));
        return Command.SINGLE_SUCCESS;
    }

    private int runToggle(CommandContext<CommandSourceStack> ctx, String settingKey, boolean enabled, Lang.Key key) {
        CommandSender sender = ctx.getSource().getSender();
        settings.update(settingKey, enabled);
        sender.sendMessage(Lang.get(key, sender));
        return Command.SINGLE_SUCCESS;
    }

    private int runSet(CommandContext<CommandSourceStack> ctx, ChatMode mode, Param param) {
        CommandSender sender = ctx.getSource().getSender();
        ParsedSetting setting = parseSetting(ctx, sender, mode, param);
        if (setting == null) {
            return 0;
        }
        List<Player> targets;
        try {
            targets = ctx.getArgument(ARG_TARGETS, PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        } catch (CommandSyntaxException ex) {
            sender.sendMessage(Lang.get(Lang.Key.TARGET_RESOLVE_FAILED, sender));
            return 0;
        }
        for (Player target : targets) {
            dataManager.registerName(target.getUniqueId(), target.getName());
            dataManager.update(target.getUniqueId(), mode, setting.change());
            reportSuccess(sender, target.getName(), setting);
        }
        return targets.size();
    }

    private int runOffline(CommandContext<CommandSourceStack> ctx, ChatMode mode, Param param) {
        CommandSender sender = ctx.getSource().getSender();
        String name = StringArgumentType.getString(ctx, ARG_TARGET);
        if (!PlayerNames.isValid(name)) {
            sender.sendMessage(Lang.get(Lang.Key.INVALID_PLAYER_NAME, sender));
            return 0;
        }
        ParsedSetting setting = parseSetting(ctx, sender, mode, param);
        if (setting == null) {
            return 0;
        }

        UUID uuid = dataManager.resolveUuid(name);
        Player online = plugin.getServer().getPlayerExact(name);
        if (uuid == null && online != null) {
            dataManager.registerName(online.getUniqueId(), online.getName());
            uuid = online.getUniqueId();
        }
        if (uuid != null) {
            dataManager.update(uuid, mode, setting.change());
            reportSuccess(sender, name, setting);
        } else {
            dataManager.updatePending(name, mode, setting.change());
            reportSuccess(sender, name, setting);
            sender.sendMessage(Lang.get(Lang.Key.OFFLINE_PENDING, sender, Placeholder.unparsed("player", name)));
        }
        return Command.SINGLE_SUCCESS;
    }

    private void reportSuccess(CommandSender sender, String playerName, ParsedSetting setting) {
        Lang.Key key = setting.fix() ? Lang.Key.FIX_SET : Lang.Key.PARAM_SET;
        sender.sendMessage(Lang.get(key, sender,
                Placeholder.unparsed("label", setting.label()),
                Placeholder.unparsed("player", playerName),
                setting.fix()
                        ? Placeholder.component("value", Lang.parse(setting.value()))
                        : Placeholder.unparsed("value", setting.value())));
    }

    // ---- value parsing ----

    /** Validated value of a set/offline command; {@code fix} is true for a real prefix or postfix text. */
    private record ParsedSetting(String label, boolean fix, String value, UnaryOperator<ChatProfile> change) {
    }

    @FunctionalInterface
    private interface ProfileExecutor {
        int run(CommandContext<CommandSourceStack> ctx, ChatMode mode, Param param);
    }

    /** Parses the value argument; tells the sender and returns {@code null} when it is invalid. */
    private @Nullable ParsedSetting parseSetting(
            CommandContext<CommandSourceStack> ctx, CommandSender sender, ChatMode mode, Param param
    ) {
        String value = StringArgumentType.getString(ctx, ARG_VALUE);
        String label = mode.key() + " " + param.key();
        boolean reset = value.equalsIgnoreCase(DEFAULT_VALUE);
        return switch (param) {
            case PREFIX, POSTFIX -> parseFormat(sender, label, param, value, reset);
            case ENABLED -> parseEnabled(sender, label, value, reset);
            case RADIUS -> parseRadius(sender, label, mode, value, reset);
        };
    }

    private @Nullable ParsedSetting parseFormat(
            CommandSender sender, String label, Param param, String value, boolean reset
    ) {
        boolean prefix = param == Param.PREFIX;
        if (reset) {
            UnaryOperator<ChatProfile> change = prefix ? p -> p.withPrefix(null) : p -> p.withPostfix(null);
            return new ParsedSetting(label, false, DEFAULT_VALUE, change);
        }
        if (value.length() > ChatProfile.MAX_FORMAT_LENGTH) {
            sender.sendMessage(Lang.get(Lang.Key.FORMAT_TOO_LONG, sender,
                    Placeholder.unparsed("max", String.valueOf(ChatProfile.MAX_FORMAT_LENGTH))));
            return null;
        }
        UnaryOperator<ChatProfile> change = prefix ? p -> p.withPrefix(value) : p -> p.withPostfix(value);
        return new ParsedSetting(label, true, value, change);
    }

    private @Nullable ParsedSetting parseEnabled(CommandSender sender, String label, String value, boolean reset) {
        if (reset) {
            return new ParsedSetting(label, false, DEFAULT_VALUE, p -> p.withEnabled(null));
        }
        String normalized = value.toLowerCase(Locale.ROOT);
        if (!normalized.equals("true") && !normalized.equals("false")) {
            sender.sendMessage(Lang.get(Lang.Key.INVALID_ENABLED_VALUE, sender));
            return null;
        }
        boolean enabled = Boolean.parseBoolean(normalized);
        return new ParsedSetting(label, false, normalized, p -> p.withEnabled(enabled));
    }

    private @Nullable ParsedSetting parseRadius(
            CommandSender sender, String label, ChatMode mode, String value, boolean reset
    ) {
        if (reset) {
            return new ParsedSetting(label, false, DEFAULT_VALUE, p -> p.withRadiusBlocks(null));
        }
        double radius;
        try {
            radius = Double.parseDouble(value);
        } catch (NumberFormatException ex) {
            radius = Double.NaN;
        }
        if (!Double.isFinite(radius) || radius < mode.minRadiusBlocks() || radius > ChatMode.MAX_RADIUS_BLOCKS) {
            sender.sendMessage(Lang.get(Lang.Key.INVALID_RADIUS, sender,
                    Placeholder.unparsed("min", formatBlocks(mode.minRadiusBlocks())),
                    Placeholder.unparsed("max", formatBlocks(ChatMode.MAX_RADIUS_BLOCKS))));
            return null;
        }
        double finalRadius = radius;
        return new ParsedSetting(label, false, formatBlocks(radius), p -> p.withRadiusBlocks(finalRadius));
    }

    // ---- suggestions and helpers ----

    private CompletableFuture<Suggestions> suggestValues(Param param, SuggestionsBuilder builder) {
        return switch (param) {
            case ENABLED -> suggest(builder, List.of("true", "false", DEFAULT_VALUE));
            case PREFIX, POSTFIX, RADIUS -> suggest(builder, List.of(DEFAULT_VALUE));
        };
    }

    private CompletableFuture<Suggestions> suggestKnownNames(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder
    ) {
        return suggest(builder, dataManager.getKnownNames());
    }

    private static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder, Collection<String> options) {
        String prefix = builder.getRemainingLowerCase();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                builder.suggest(option);
            }
        }
        return builder.buildFuture();
    }

    private static boolean isAdmin(CommandSourceStack source) {
        return source.getSender().hasPermission(Permissions.ADMIN);
    }

    private static String formatBlocks(double blocks) {
        return String.format(Locale.ROOT, "%.1f", blocks);
    }
}
