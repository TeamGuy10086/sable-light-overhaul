package dev.sablelightoverhaul.client;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class ExplosionSurfaceFloorTest {
 final Vec3 start=new Vec3(517,-47.84658,-986),end=start.add(0,-3.5,0),up=new Vec3(0,1,0);
 @Test void ordinaryGroundKeepsItsHeight(){assertEquals(-49,ExplosionSurfaceFloor.checkedFloor(start,end,new Vec3(517,-49,-986),up));}
 @Test void storageHeightFromReportedCaseCannotLiftSmoke(){assertTrue(Double.isNaN(ExplosionSurfaceFloor.checkedFloor(start,end,new Vec3(517,128.8765,-986),up)));}
 @Test void globalPlotAllocationMustNotPassAsWorldPoint(){assertTrue(Double.isNaN(ExplosionSurfaceFloor.checkedFloor(start,end,new Vec3(1000000,-49,1000000),up)));}
 @Test void transformedTiltedFloorIsAccepted(){assertEquals(-49,ExplosionSurfaceFloor.checkedFloor(start,end,new Vec3(517,-49,-986),new Vec3(.5,.866,0)));}
 @Test void ceilingsAndWallsAreNotFloors(){for(var n:new Vec3[]{new Vec3(0,-1,0),new Vec3(1,0,0)})assertTrue(Double.isNaN(ExplosionSurfaceFloor.checkedFloor(start,end,new Vec3(517,-49,-986),n)));}
 @Test void tooDistantOrNonFiniteHitsAreRejected(){assertTrue(Double.isNaN(ExplosionSurfaceFloor.checkedFloor(start,end,new Vec3(517,-52,-986),up)));assertTrue(Double.isNaN(ExplosionSurfaceFloor.checkedFloor(start,end,new Vec3(Double.NaN,-49,-986),up)));}
}
