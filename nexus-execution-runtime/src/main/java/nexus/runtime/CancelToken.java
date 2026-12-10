package nexus.runtime;

public final class CancelToken {
    private volatile boolean cancelled;
    public void cancel() { cancelled = true; }
    public boolean isCancelled() { return cancelled; }
    public static CancelToken none() { return new CancelToken(); }
}
