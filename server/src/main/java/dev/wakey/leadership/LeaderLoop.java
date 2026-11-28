package dev.wakey.leadership;

/**
 * A background loop that may run only while this instance holds the named leader lease. The
 * {@link LeaderLoopRunner} owns the lease and the thread; a loop only provides one step of work.
 */
public interface LeaderLoop {

    String leaseName();

    void runOnce();
}
