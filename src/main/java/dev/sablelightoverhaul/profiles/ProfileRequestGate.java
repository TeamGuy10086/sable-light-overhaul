package dev.sablelightoverhaul.profiles;

import java.util.Objects;
import java.util.WeakHashMap;

/** Per-connection, per-dimension full-table cooldown; server pushes also satisfy a pending request. */
public final class ProfileRequestGate {
    public static final long INTERVAL_TICKS = 100;
    private record Entry(Object dimension, long tick) {}
    private final WeakHashMap<Object, Entry> last = new WeakHashMap<>();

    public boolean allow(Object connection, Object dimension, long tick) {
        Entry previous = last.get(connection);
        if (previous != null && Objects.equals(previous.dimension(), dimension)
            && tick >= previous.tick() && tick - previous.tick() < INTERVAL_TICKS) return false;
        sent(connection, dimension, tick);
        return true;
    }

    public void sent(Object connection, Object dimension, long tick) {
        last.put(connection, new Entry(dimension, tick));
    }

    public void forget(Object connection) { last.remove(connection); }
}
