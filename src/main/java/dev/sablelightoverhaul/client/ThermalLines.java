package dev.sablelightoverhaul.client;

import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Frame-local heat geometry. No simulation, world retention or network traffic. */
public final class ThermalLines {
    public static final int LIMIT=4096;
    public record Line(Vec3 start,Vec3 end,float width,float temperature) {}
    private static final LinkedHashMap<Object,Line> pending=new LinkedHashMap<>();
    private ThermalLines() {}
    public static void clear(){pending.clear();}
    public static boolean offer(Object id,Vec3 start,Vec3 end,float width,float temperature){
        if(id==null || !finite(start) || !finite(end) || !Float.isFinite(width)
            || !Float.isFinite(temperature) || width<=0 || temperature<=0)return false;
        double length=start.distanceToSqr(end);
        if(length<1e-12 || length>256.*256)return false;
        if(pending.size()>=LIMIT && !pending.containsKey(id))return true;
        pending.put(id,new Line(start,end,Math.min(width,1),Math.min(temperature,1)));
        return true;
    }
    public static List<Line> drain(){var result=List.copyOf(pending.values());clear();return result;}
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    /** Camera-facing width vector; total width stays in world units, including axial views. */
    static Vec3 side(Line line,Vec3 eye){
        Vec3 axis=line.end.subtract(line.start).normalize();
        Vec3 side=axis.cross(eye.subtract(line.start.add(line.end).scale(.5)));
        if(side.lengthSqr()<1e-12)side=axis.cross(Math.abs(axis.y)<.9?new Vec3(0,1,0):new Vec3(1,0,0));
        return side.normalize().scale(line.width*.5);
    }
}
