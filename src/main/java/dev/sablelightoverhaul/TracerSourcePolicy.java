package dev.sablelightoverhaul;

import java.util.LinkedHashMap;
import java.util.UUID;

/** World-scoped explicit declarations only. Never infer a weapon from speed or AP type. */
public final class TracerSourcePolicy {
    public static final int MAX_SOURCES=2048;
    private final LinkedHashMap<UUID,Style> lengths=new LinkedHashMap<>();
    public record Style(double length,double minimumTravel){}
    private Object world;
    public void bind(Object next){if(world!=next){lengths.clear();world=next;}}
    public void declare(Object level,UUID source,double length){
        declare(level,source,length,0);
    }
    public void declare(Object level,UUID source,double length,double minimumTravel){
        validate(source,length);validateMinimum(minimumTravel);bind(level);if(level==null)return;
        lengths.put(source,new Style(length,minimumTravel));while(lengths.size()>MAX_SOURCES)lengths.pollFirstEntry();
    }
    public void clear(Object level,UUID source){if(level==world)lengths.remove(source);}
    public double find(Object level,UUID source){var style=findStyle(level,source);return style==null?Double.NaN:style.length();}
    public Style findStyle(Object level,UUID source){return level!=null&&level==world&&source!=null?lengths.get(source):null;}
    public static void validateMinimum(double value){if(!Double.isFinite(value)||value<0||value>128)throw new IllegalArgumentException("minimum travel must be 0..128 blocks");}
    public static void validate(UUID source,double length){if(source==null||!Double.isFinite(length)||length<.1||length>128)throw new IllegalArgumentException("source tracer length must be .1..128 world blocks");}
    /** Lock the first explicit style for this individual live tracer, even after source unload. */
    public static double lock(double previous,double declared){return Double.isNaN(previous)?declared:previous;}
    /** Applied after every legacy branch, including the slow-frame 30-block exposure path. */
    public static double budget(double legacy,double locked){return Double.isNaN(locked)?legacy:Math.min(legacy,locked);}
}
