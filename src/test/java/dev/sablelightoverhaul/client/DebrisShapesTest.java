package dev.sablelightoverhaul.client;

import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class DebrisShapesTest {
    private final DebrisShapes.Shape[] shapes=DebrisShapes.create();
    private static double[] sub(float[] a,float[] b) { return new double[]{a[0]-b[0],a[1]-b[1],a[2]-b[2]}; }
    private static double[] cross(double[] a,double[] b) {return new double[]{a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]};}
    private static double dot(double[] a,double[] b) {return a[0]*b[0]+a[1]*b[1]+a[2]*b[2];}
    private static double[] vector(float[] v) {return new double[]{v[0],v[1],v[2]};}

    @Test void eightSharedMeshesStayWithinTwelveEffectiveTriangles() {
        assertEquals(8,shapes.length);
        var names=new HashSet<String>();
        for(var shape:shapes) {
            assertTrue(names.add(shape.name()));
            assertTrue(shape.triangleCount()>=4 && shape.triangleCount()<=12,shape.name());
            for(var face:shape.faces())assertTrue(face.length==3 || face.length==4);
        }
    }

    @Test void allSolidsHaveClosedConsistentlyOrientedEdgesAndEulerCharacteristicTwo() {
        for(var shape:shapes) {
            var count=new HashMap<String,Integer>();var direction=new HashMap<String,Integer>();
            for(var face:shape.faces())for(int i=0;i<face.length;i++) {
                int a=face[i],b=face[(i+1)%face.length];
                assertTrue(a>=0 && a<shape.vertices().length);assertNotEquals(a,b);
                var key=Math.min(a,b)+":"+Math.max(a,b);
                count.merge(key,1,Integer::sum);direction.merge(key,a<b?1:-1,Integer::sum);
            }
            for(var edge:count.keySet()) {assertEquals(2,count.get(edge),shape.name()+edge);assertEquals(0,direction.get(edge),shape.name()+edge);}
            assertEquals(2,shape.vertices().length-count.size()+shape.faces().length,shape.name());
        }
    }

    @Test void facesAreNonzeroPlanarConvexAndPointOutward() {
        for(var shape:shapes)for(var face:shape.faces()) {
            var a=shape.vertices()[face[0]];
            var n=cross(sub(shape.vertices()[face[1]],a),sub(shape.vertices()[face[2]],a));
            assertTrue(dot(n,n)>1e-8,shape.name());
            assertTrue(dot(n,vector(a))>1e-6,shape.name());
            for(int index:face)assertEquals(0,dot(n,sub(shape.vertices()[index],a)),1e-6,shape.name());
            for(var v:shape.vertices())assertTrue(dot(n,sub(v,a))<1e-6,shape.name());
            for(int i=1;i<face.length-1;i++) {
                var tri=cross(sub(shape.vertices()[face[i]],a),sub(shape.vertices()[face[i+1]],a));
                assertTrue(dot(n,tri)>1e-8,shape.name());
            }
        }
    }

    @Test void allShapesHavePositiveVolumeAndFiniteBoundedCoordinates() {
        for(var shape:shapes) {
            double volume6=0;
            for(var v:shape.vertices())for(float c:v)assertTrue(Float.isFinite(c)&&Math.abs(c)<=.9f);
            for(var face:shape.faces())for(int i=1;i<face.length-1;i++) {
                volume6+=dot(vector(shape.vertices()[face[0]]),cross(vector(shape.vertices()[face[i]]),vector(shape.vertices()[face[i+1]])));
            }
            assertTrue(volume6>1e-4,shape.name());
        }
    }

    @Test void thinAndThickVariantsHaveDeliberatelyDifferentProportions() {
        assertTrue(thickness("block")>.8);
        assertTrue(thickness("thick_brick")>.5);
        assertTrue(thickness("thin_plate")<.12);
        assertTrue(thickness("triangular_flake")<.12);
        var longShape=java.util.Arrays.stream(shapes).filter(s->s.name().equals("long_splinter")).findFirst().orElseThrow();
        assertTrue(span(longShape,0)/span(longShape,1)>10);
    }
    private double thickness(String name) {return span(java.util.Arrays.stream(shapes).filter(s->s.name().equals(name)).findFirst().orElseThrow(),1);}
    private static double span(DebrisShapes.Shape shape,int axis) {
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(var v:shape.vertices()) {min=Math.min(min,v[axis]);max=Math.max(max,v[axis]);}
        return max-min;
    }
}
