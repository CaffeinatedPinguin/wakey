/**
 * The executor role: the check scheduler and the HTTP check implementation. It reads the due checks
 * and the egress policy from the main package of {@code checks}, runs every measurement on bounded
 * virtual threads and publishes the results back to {@code checks}. Reactor Netty stays inside this
 * module.
 */
@NullMarked
package dev.wakey.executor;

import org.jspecify.annotations.NullMarked;
