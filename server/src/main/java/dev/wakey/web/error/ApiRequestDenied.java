package dev.wakey.web.error;

/**
 * An application event published when the web layer answers a request with a domain 403. The
 * security module turns it into an audit entry, so the web module does not depend on the audit
 * module.
 */
public record ApiRequestDenied(String reason) {}
