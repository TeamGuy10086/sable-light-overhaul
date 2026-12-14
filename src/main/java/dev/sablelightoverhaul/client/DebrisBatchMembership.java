package dev.sablelightoverhaul.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Mutable client-tick membership with immutable, revisioned render-thread snapshots. */
final class DebrisBatchMembership<T> {
    record Snapshot<T>(long revision, List<T> entries) {}
    private final ArrayList<T> entries = new ArrayList<>();
    private Snapshot<T> snapshot = new Snapshot<>(0, List.of());
    private boolean dirty;

    synchronized void add(T entry) {
        entries.add(java.util.Objects.requireNonNull(entry));
        dirty = true;
    }

    synchronized int removeIf(Predicate<? super T> remove) {
        int before = entries.size();
        // ArrayList.removeIf compacts once instead of shifting the tail for every expired fragment.
        if (entries.removeIf(remove)) dirty = true;
        return before - entries.size();
    }

    synchronized void changed() { dirty = true; }

    synchronized boolean isEmpty() { return entries.isEmpty(); }

    synchronized Snapshot<T> snapshot() {
        if (dirty) {
            snapshot = new Snapshot<>(snapshot.revision() + 1, List.copyOf(entries));
            dirty = false;
        }
        return snapshot;
    }
}
