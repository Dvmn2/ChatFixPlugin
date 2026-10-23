package net.dvmn2.chatfixplugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.Map;

/**
 * Plugin messages in Russian and English. Every message is a MiniMessage template;
 * dynamic values are passed as tag resolvers and never concatenated into the template.
 */
public final class Lang {

    /** Message keys. */
    public enum Key {
        RELOADED,
        TARGET_RESOLVE_FAILED,
        INVALID_PLAYER_NAME,
        INVALID_ENABLED_VALUE,
        INVALID_RADIUS,
        FORMAT_TOO_LONG,
        FIX_SET,
        PARAM_SET,
        OFFLINE_PENDING,
        LOCAL_RADIUS_SET,
        WORLD_RADIUS_SET,
        LOCAL_CHAT_ENABLED,
        LOCAL_CHAT_DISABLED,
        WORLD_CHAT_ENABLED,
        WORLD_CHAT_DISABLED,
        GLOBAL_CHAT_ENABLED,
        GLOBAL_CHAT_DISABLED,
        FEEDBACK_ENABLED,
        FEEDBACK_DISABLED,
        LOCAL_CHAT_IS_DISABLED,
        WORLD_CHAT_IS_DISABLED,
        GLOBAL_CHAT_IS_DISABLED,
        EMPTY_HAND,
        INV_LABEL,
        INV_HOVER,
        INV_TITLE
    }

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final Map<Key, String> RU = new EnumMap<>(Key.class);
    private static final Map<Key, String> EN = new EnumMap<>(Key.class);

    private static volatile String language = "auto";

    static {
        RU.put(Key.RELOADED, "<green>Конфигурация перезагружена.");
        EN.put(Key.RELOADED, "<green>Configuration reloaded.");

        RU.put(Key.TARGET_RESOLVE_FAILED, "<red>Не удалось определить игроков по селектору.");
        EN.put(Key.TARGET_RESOLVE_FAILED, "<red>Could not resolve the player selector.");

        RU.put(Key.INVALID_PLAYER_NAME, "<red>Некорректный ник: допустимы латиница, цифры и _ (до 16 символов).");
        EN.put(Key.INVALID_PLAYER_NAME, "<red>Invalid player name: use letters, digits and _ (up to 16 characters).");

        RU.put(Key.INVALID_ENABLED_VALUE, "<red>Для enabled допустимы значения true, false или default.");
        EN.put(Key.INVALID_ENABLED_VALUE, "<red>Allowed values for enabled are true, false or default.");

        RU.put(Key.INVALID_RADIUS,
                "<red>Радиус должен быть числом от <min> до <max> блоков или default.");
        EN.put(Key.INVALID_RADIUS,
                "<red>The radius must be a number from <min> to <max> blocks, or default.");

        RU.put(Key.FORMAT_TOO_LONG, "<red>Слишком длинный текст: максимум <max> символов.");
        EN.put(Key.FORMAT_TOO_LONG, "<red>The text is too long: at most <max> characters.");

        RU.put(Key.FIX_SET, "<green>Фикс (<label>) для <player> установлен:</green> <value>");
        EN.put(Key.FIX_SET, "<green>Fix (<label>) for <player> set to:</green> <value>");

        RU.put(Key.PARAM_SET, "<green>Параметр (<label>) для <player> установлен: <value>");
        EN.put(Key.PARAM_SET, "<green>Parameter (<label>) for <player> set to: <value>");

        RU.put(Key.OFFLINE_PENDING,
                "<yellow>Игрок <player> ещё не заходил на сервер: настройки применятся при первом входе.");
        EN.put(Key.OFFLINE_PENDING,
                "<yellow>Player <player> has not joined yet: the settings apply on their first join.");

        RU.put(Key.LOCAL_RADIUS_SET, "<green>Радиус локального чата: <value> бл.");
        EN.put(Key.LOCAL_RADIUS_SET, "<green>Local chat radius: <value> blocks.");

        RU.put(Key.WORLD_RADIUS_SET, "<green>Радиус мирового чата: <value> бл. (0 — весь мир).");
        EN.put(Key.WORLD_RADIUS_SET, "<green>World chat radius: <value> blocks (0 means the whole world).");

        RU.put(Key.LOCAL_CHAT_ENABLED, "<green>Локальный чат включён.");
        EN.put(Key.LOCAL_CHAT_ENABLED, "<green>Local chat enabled.");
        RU.put(Key.LOCAL_CHAT_DISABLED, "<green>Локальный чат выключен.");
        EN.put(Key.LOCAL_CHAT_DISABLED, "<green>Local chat disabled.");

        RU.put(Key.WORLD_CHAT_ENABLED, "<green>Мировой чат включён.");
        EN.put(Key.WORLD_CHAT_ENABLED, "<green>World chat enabled.");
        RU.put(Key.WORLD_CHAT_DISABLED, "<green>Мировой чат выключен.");
        EN.put(Key.WORLD_CHAT_DISABLED, "<green>World chat disabled.");

        RU.put(Key.GLOBAL_CHAT_ENABLED, "<green>Глобальный чат включён.");
        EN.put(Key.GLOBAL_CHAT_ENABLED, "<green>Global chat enabled.");
        RU.put(Key.GLOBAL_CHAT_DISABLED, "<green>Глобальный чат выключен.");
        EN.put(Key.GLOBAL_CHAT_DISABLED, "<green>Global chat disabled.");

        RU.put(Key.FEEDBACK_ENABLED, "<green>Уведомления о выключенных чатах включены.");
        EN.put(Key.FEEDBACK_ENABLED, "<green>Notifications about disabled chats enabled.");
        RU.put(Key.FEEDBACK_DISABLED, "<green>Уведомления о выключенных чатах выключены.");
        EN.put(Key.FEEDBACK_DISABLED, "<green>Notifications about disabled chats disabled.");

        RU.put(Key.LOCAL_CHAT_IS_DISABLED, "<red>Локальный чат отключён.");
        EN.put(Key.LOCAL_CHAT_IS_DISABLED, "<red>Local chat is disabled.");
        RU.put(Key.WORLD_CHAT_IS_DISABLED, "<red>Мировой чат отключён.");
        EN.put(Key.WORLD_CHAT_IS_DISABLED, "<red>World chat is disabled.");
        RU.put(Key.GLOBAL_CHAT_IS_DISABLED, "<red>Глобальный чат отключён.");
        EN.put(Key.GLOBAL_CHAT_IS_DISABLED, "<red>Global chat is disabled.");

        RU.put(Key.EMPTY_HAND, "<gray>[Пустая рука]");
        EN.put(Key.EMPTY_HAND, "<gray>[Empty hand]");

        RU.put(Key.INV_LABEL, "<aqua>[Инвентарь <player>]");
        EN.put(Key.INV_LABEL, "<aqua>[<player>'s inventory]");

        RU.put(Key.INV_HOVER, "<gray>Нажмите, чтобы посмотреть инвентарь");
        EN.put(Key.INV_HOVER, "<gray>Click to view the inventory");

        RU.put(Key.INV_TITLE, "Инвентарь <player>");
        EN.put(Key.INV_TITLE, "<player>'s inventory");

        for (Key key : Key.values()) {
            if (!RU.containsKey(key) || !EN.containsKey(key)) {
                throw new IllegalStateException("Missing translation for " + key);
            }
        }
    }

    private Lang() {
    }

    /** Sets the plugin language: "ru", "en" or "auto" (client locale for players). */
    public static void setLanguage(String value) {
        language = value;
    }

    /** Renders a message for the recipient, in the recipient's language. */
    public static Component get(Key key, CommandSender recipient, TagResolver... resolvers) {
        return parse(table(recipient).get(key), resolvers);
    }

    /** Parses an arbitrary MiniMessage template. */
    public static Component parse(String template, TagResolver... resolvers) {
        return MINI.deserialize(template, resolvers);
    }

    private static Map<Key, String> table(CommandSender recipient) {
        String current = language;
        if ("ru".equals(current)) {
            return RU;
        }
        if ("en".equals(current)) {
            return EN;
        }
        if (recipient instanceof Player player
                && player.locale().getLanguage().equals("ru")) {
            return RU;
        }
        return EN;
    }
}
