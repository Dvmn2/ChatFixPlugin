package net.dvmn2.chatfixplugin.util;

import java.util.regex.Pattern;

/** Validation of Minecraft player names. */
public final class PlayerNames {

    private static final Pattern VALID_NAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");

    private PlayerNames() {
    }

    public static boolean isValid(String name) {
        return VALID_NAME.matcher(name).matches();
    }
}
