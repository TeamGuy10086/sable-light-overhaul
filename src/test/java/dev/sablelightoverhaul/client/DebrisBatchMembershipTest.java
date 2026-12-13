package dev.sablelightoverhaul.client;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class DebrisBatchMembershipTest {
    @Test void publishedFrameRemainsImmutableWhileMembersChange() {
        var batch = new DebrisBatchMembership<Integer>();
        batch.add(1); batch.add(2);
        var first = batch.snapshot();
        assertThrows(UnsupportedOperationException.class, () -> first.entries().add(3));
        assertEquals(1, batch.removeIf(i -> i == 1));
        batch.add(3);
        assertEquals(List.of(1,2), first.entries());
        assertEquals(List.of(2,3), batch.snapshot().entries());
        assertTrue(batch.snapshot().revision() > first.revision());
    }

    @Test void steadyFrameReusesSnapshotAndNoRemovalDoesNotInvalidate() {
        var batch = new DebrisBatchMembership<Object>();
        batch.add(new Object());
        var frame = batch.snapshot();
        assertEquals(0, batch.removeIf(i -> false));
        assertSame(frame, batch.snapshot());
        assertSame(frame, batch.snapshot());
    }

    @Test void massExpiryVisitsEachMemberOnceAndCanBeReused() {
        var batch = new DebrisBatchMembership<Integer>();
        IntStream.range(0,4096).forEach(batch::add);
        var old = batch.snapshot();
        int[] visits = new int[4096];
        assertEquals(4096, batch.removeIf(i -> { visits[i]++; return true; }));
        for (int visitsForMember : visits) assertEquals(1, visitsForMember);
        assertTrue(batch.isEmpty());
        assertEquals(4096,old.entries().size());
        assertEquals(List.of(),batch.snapshot().entries());
        batch.add(9);
        assertEquals(List.of(9),batch.snapshot().entries());
    }

    @Test void selectiveExpiryRetainsOrderAndReferenceIdentity() {
        var batch = new DebrisBatchMembership<Object>();
        Object a=new String("equal"),b=new String("equal"),c=new Object();
        batch.add(a);batch.add(b);batch.add(c);
        assertEquals(1,batch.removeIf(i -> i==b));
        assertSame(a,batch.snapshot().entries().get(0));
        assertSame(c,batch.snapshot().entries().get(1));
    }

    @Test void producerCannotChangeAnAlreadyPublishedRenderFrame() throws Exception {
        var batch = new DebrisBatchMembership<Integer>();
        IntStream.range(0,1000).forEach(batch::add);
        var renderFrame = batch.snapshot();
        var start = new CountDownLatch(1);
        try(var executor=Executors.newSingleThreadExecutor()) {
            var producer=executor.submit(() -> {
                start.await();
                batch.removeIf(i -> i<500);
                IntStream.range(1000,1500).forEach(batch::add);
                return batch.snapshot();
            });
            start.countDown();
            var next = producer.get(5,TimeUnit.SECONDS);
            assertEquals(IntStream.range(0,1000).boxed().toList(),renderFrame.entries());
            assertEquals(IntStream.range(500,1500).boxed().toList(),next.entries());
        }
    }

    @Test void throwingExpiryPredicateDoesNotPartiallyCompactMembership() {
        var batch=new DebrisBatchMembership<Integer>();
        IntStream.range(0,5).forEach(batch::add);
        var before=batch.snapshot();
        assertThrows(IllegalStateException.class,()->batch.removeIf(i->{
            if(i==3)throw new IllegalStateException("aborted tick");
            return i<2;
        }));
        assertSame(before,batch.snapshot());
        assertEquals(List.of(0,1,2,3,4),before.entries());
        assertEquals(2,batch.removeIf(i->i<2));
        assertEquals(List.of(2,3,4),batch.snapshot().entries());
    }
}
