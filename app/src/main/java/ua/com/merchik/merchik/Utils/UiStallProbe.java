package ua.com.merchik.merchik.Utils;

final class UiStallProbe {
    static final long THRESHOLD_MS = 3_000L;

    static final class Ping {
        final long postedAt;
        private boolean reported;

        Ping(long postedAt) {
            this.postedAt = postedAt;
        }
    }

    private boolean foreground;
    private Ping pending;

    synchronized void setForeground(boolean foreground) {
        this.foreground = foreground;
        pending = null;
    }

    synchronized Ping postIfIdle(long now) {
        if (!foreground || pending != null) return null;
        pending = new Ping(now);
        return pending;
    }

    synchronized Ping overdue(long now) {
        return pending != null && !pending.reported && now - pending.postedAt > THRESHOLD_MS ? pending : null;
    }

    synchronized boolean markReported(Ping ping) {
        if (ping == null || ping != pending || ping.reported) return false;
        ping.reported = true;
        return true;
    }

    synchronized long acknowledge(Ping ping, long now) {
        if (ping == null || ping != pending) return 0L;
        pending = null;
        return ping.reported ? now - ping.postedAt : 0L;
    }
}
