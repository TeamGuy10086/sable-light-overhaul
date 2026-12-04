package dev.sablelightoverhaul.profiles;

import java.util.WeakHashMap;
import java.util.function.Supplier;

/** Short-lived validated snapshots, including rejected oversized tables. Keys do not keep worlds alive. */
public final class ProfileSnapshotCache<K, V> {
    private record Entry<V>(long tick, V value) {}
    private final WeakHashMap<K, Entry<V>> entries = new WeakHashMap<>();

    public V get(K key, long tick, Supplier<V> build) {
        Entry<V> old = entries.get(key);
        if (old != null && tick >= old.tick() && tick - old.tick() < 20) return old.value();
        V value = build.get();
        entries.put(key, new Entry<>(tick, value));
        return value;
    }

    public void invalidate(K key) { entries.remove(key); }
}
