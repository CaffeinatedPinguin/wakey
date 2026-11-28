package dev.wakey.executor.internal;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;

/** The phase marks of one check, recorded by the resolver, the client callbacks and the TLS handler. */
final class HttpCheckPhases {

    private static final long UNSET = -1L;

    private final Instant checkedAt;

    private final long startedNanos = System.nanoTime();

    private final AtomicLong dnsNanos = new AtomicLong(UNSET);

    private final AtomicLong connectNanos = new AtomicLong(UNSET);

    private final AtomicLong tlsNanos = new AtomicLong(UNSET);

    private final AtomicLong firstByteNanos = new AtomicLong(UNSET);

    HttpCheckPhases(Instant checkedAt) {
        this.checkedAt = checkedAt;
    }

    void dnsFinished() {
        mark(dnsNanos);
    }

    void connected() {
        mark(connectNanos);
    }

    void tlsFinished() {
        mark(tlsNanos);
    }

    void firstByte() {
        mark(firstByteNanos);
    }

    /** Tells whether the TCP connection was established before the failure. */
    boolean isConnected() {
        return connectNanos.get() != UNSET;
    }

    /** The moment the check started, taken from the injected clock. */
    Instant checkedAt() {
        return checkedAt;
    }

    /** The total wall time of the check so far, the only total duration of one check. */
    long totalMillis() {
        return elapsed(startedNanos, System.nanoTime());
    }

    /** The budget left for the next step, or null when the check used its whole budget. */
    @Nullable
    Duration remaining(Duration budget) {
        long leftNanos = budget.toNanos() - (System.nanoTime() - startedNanos);
        if (leftNanos <= 0) {
            return null;
        }
        return Duration.ofNanos(leftNanos);
    }

    Data data() {
        long dns = dnsNanos.get();
        long connect = connectNanos.get();
        long tls = tlsNanos.get();
        long firstByte = firstByteNanos.get();
        long firstByteFrom = tls == UNSET ? connect : tls;
        return new Data(
                phase(startedNanos, dns),
                phase(dns, connect),
                phase(connect, tls),
                phase(firstByteFrom, firstByte),
                totalMillis());
    }

    private static void mark(AtomicLong mark) {
        mark.compareAndSet(UNSET, System.nanoTime());
    }

    private static @Nullable Long phase(long from, long to) {
        if (from == UNSET || to == UNSET) {
            return null;
        }
        return elapsed(from, to);
    }

    private static long elapsed(long from, long to) {
        return TimeUnit.NANOSECONDS.toMillis(Math.max(0L, to - from));
    }

    /** The JSON shape of a check's phases, in milliseconds. */
    record Data(
            @Nullable Long dnsMs,
            @Nullable Long connectMs,
            @Nullable Long tlsMs,
            @Nullable Long firstByteMs,
            long totalMs) {}
}
