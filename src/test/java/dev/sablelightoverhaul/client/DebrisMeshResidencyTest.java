package dev.sablelightoverhaul.client;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DebrisMeshResidencyTest {
    static class Owned implements DebrisResidentMesh {}
    static class Ref {int count=1,acquires,releases;boolean deleted;
        void acquire(){if(deleted)throw new IllegalStateException();count++;acquires++;}
        void release(){if(deleted || count==0)throw new IllegalStateException();releases++;if(--count==0)deleted=true;}
    }
    static boolean retain(Object pool,Object mesh,Ref ref){return DebrisMeshResidency.retain(pool,mesh,ref::acquire,ref::release,()->ref.deleted);}
    @AfterEach void clear(){DebrisMeshResidency.releaseAll();}
    @Test void onlyOwnedFragmentMeshesAreRetained(){var r=new Ref();assertFalse(retain(new Object(),new Object(),r));assertEquals(0,r.acquires);assertEquals(0,DebrisMeshResidency.retainedMeshes());}
    @Test void repeatedAllocationAddsExactlyOneReference(){var pool=new Object();var mesh=new Owned();var ref=new Ref();for(int i=0;i<100;i++)assertTrue(retain(pool,mesh,ref));assertEquals(1,ref.acquires);ref.release();assertFalse(ref.deleted);DebrisMeshResidency.releasePool(pool);assertTrue(ref.deleted);assertEquals(2,ref.releases);}
    @Test void eightMeshCapFallsBackWithoutAcquiring(){var pool=new Object();for(int i=0;i<8;i++)assertTrue(retain(pool,new Owned(),new Ref()));var extra=new Ref();assertFalse(retain(pool,new Owned(),extra));assertEquals(0,extra.acquires);assertEquals(8,DebrisMeshResidency.retainedMeshes());}
    @Test void eightPoolCapFallsBackWithoutAcquiring(){for(int i=0;i<8;i++)assertTrue(retain(new Object(),new Owned(),new Ref()));var extra=new Ref();assertFalse(retain(new Object(),new Owned(),extra));assertEquals(0,extra.acquires);assertEquals(8,DebrisMeshResidency.retainedPools());}
    @Test void deleteAndReloadCleanupAreIdempotent(){var pool=new Object();var ref=new Ref();retain(pool,new Owned(),ref);DebrisMeshResidency.releasePool(pool);DebrisMeshResidency.releasePool(pool);DebrisMeshResidency.releaseAll();assertEquals(1,ref.releases);assertEquals(1,ref.count);assertEquals(0,DebrisMeshResidency.retainedPools());}
    @Test void reloadReleasesAllPoolsAndAllowsFreshResources(){for(int i=0;i<3;i++)retain(new Object(),new Owned(),new Ref());DebrisMeshResidency.releaseAll();assertEquals(0,DebrisMeshResidency.retainedMeshes());assertTrue(retain(new Object(),new Owned(),new Ref()));assertEquals(1,DebrisMeshResidency.retainedMeshes());}
    @Test void externalDeletionDoesNotCauseASecondRelease(){var ref=new Ref();var pool=new Object();retain(pool,new Owned(),ref);ref.deleted=true;DebrisMeshResidency.releasePool(pool);assertEquals(0,ref.releases);}
    @Test void acquireFailureDoesNotPublishAnIncompleteLease(){assertThrows(IllegalStateException.class,()->DebrisMeshResidency.retain(new Object(),new Owned(),()->{throw new IllegalStateException();},()->fail("not acquired"),()->false));assertEquals(0,DebrisMeshResidency.retainedMeshes());}
    @Test void equalButNonidenticalMeshesAndPoolsHaveIndependentLeases(){class EqualMesh extends Owned {public boolean equals(Object o){return true;}public int hashCode(){return 1;}}var pool=new Object();var a=new Ref();var b=new Ref();retain(pool,new EqualMesh(),a);retain(pool,new EqualMesh(),b);assertEquals(2,DebrisMeshResidency.retainedMeshes());}
    @Test void alreadyDeletedResourceIsNotResurrected(){var ref=new Ref();ref.deleted=true;assertFalse(retain(new Object(),new Owned(),ref));assertEquals(0,ref.acquires);}
}
