package dev.sablelightoverhaul.client;

import java.util.IdentityHashMap;
import java.util.function.BooleanSupplier;

/** Bounded resource leases, never entity/instance placeholders. No Flywheel linkage in this class. */
public final class DebrisMeshResidency {
    static final int MAX_POOLS=8, MAX_MESHES_PER_POOL=8;
    private record Lease(Runnable release, BooleanSupplier deleted) {}
    private static final IdentityHashMap<Object,IdentityHashMap<Object,Lease>> POOLS=new IdentityHashMap<>();

    public static synchronized boolean retain(Object pool,Object mesh,Runnable acquire,Runnable release,BooleanSupplier deleted) {
        if (!(mesh instanceof DebrisResidentMesh) || pool==null) return false;
        var leases=POOLS.get(pool);
        if (leases!=null && leases.containsKey(mesh)) return true;
        if (leases==null && POOLS.size()>=MAX_POOLS) return false;
        if (leases!=null && leases.size()>=MAX_MESHES_PER_POOL) return false;
        if (deleted.getAsBoolean()) return false;
        acquire.run();
        if (leases==null) {leases=new IdentityHashMap<>();POOLS.put(pool,leases);}
        leases.put(mesh,new Lease(release,deleted));
        return true;
    }

    public static synchronized void releasePool(Object pool) {
        var leases=POOLS.remove(pool);
        if(leases!=null)for(var lease:leases.values())if(!lease.deleted.getAsBoolean())lease.release.run();
    }

    public static synchronized void releaseAll() {
        // Remove bookkeeping before releasing: disposal is idempotent and releases cannot retain old pools.
        var old=new IdentityHashMap<>(POOLS);POOLS.clear();
        for(var leases:old.values())for(var lease:leases.values())if(!lease.deleted.getAsBoolean())lease.release.run();
    }
    public static synchronized int retainedPools(){return POOLS.size();}
    public static synchronized int retainedMeshes(){int n=0;for(var p:POOLS.values())n+=p.size();return n;}
}
