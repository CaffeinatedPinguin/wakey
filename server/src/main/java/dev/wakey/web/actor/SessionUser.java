package dev.wakey.web.actor;

/** A caller that must come from a session; API tokens never manage tokens. */
public record SessionUser(CurrentUser user) {}
