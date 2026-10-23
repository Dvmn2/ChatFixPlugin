package net.dvmn2.chatfixplugin.model;

/** Outcome of handling one chat message. */
public enum SendResult {
    /** The message was delivered. */
    DELIVERED,
    /** The message had no text after its trigger. */
    EMPTY,
    /** Local chat is disabled and feedback is on. */
    LOCAL_DISABLED,
    /** World chat is disabled and feedback is on. */
    WORLD_DISABLED,
    /** Global chat is disabled and feedback is on. */
    GLOBAL_DISABLED,
    /** The mode is disabled, feedback is off and the fallback could not deliver either. */
    DROPPED
}
