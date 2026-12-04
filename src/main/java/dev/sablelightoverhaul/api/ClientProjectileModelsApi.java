package dev.sablelightoverhaul.api;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client model policy, independent of native versus mathematical flight and of tracer/smoke effects.
 * Does not create a projectile or invent missing flight/model data. Providers retain their model ownership. */
public final class ClientProjectileModelsApi {
    public static final int VERSION=1;
    public static final double DEFAULT_LOD_DISTANCE=30;
    public enum Kind { SHELL, AUTOCANNON, MISSILE, ROCKET }
    public record Profile(Kind kind,boolean supplement,double lodDistance) {
        public Profile {
            if(kind==null||!Double.isFinite(lodDistance)||lodDistance<=0||lodDistance>2048)
                throw new IllegalArgumentException("projectile model profile");
        }
    }
    private static final Map<String,Profile> profiles=new ConcurrentHashMap<>();
    private static final Map<String,Profile> defaults=new ConcurrentHashMap<>();
    private static final Profile HIDDEN_SHELL=new Profile(Kind.SHELL,false,DEFAULT_LOD_DISTANCE);
    private ClientProjectileModelsApi(){}
    /** Declare the semantic category; missile/rocket bodies default on, shells/autocannons off. */
    public static void declare(String type,Kind kind){register(type,new Profile(kind,kind==Kind.MISSILE||kind==Kind.ROCKET,DEFAULT_LOD_DISTANCE));}
    /** Explicit request, including ordinary shells which otherwise stay off. Register once at client init. */
    public static void request(String type,Kind kind){register(type,new Profile(kind,true,DEFAULT_LOD_DISTANCE));}
    public static void register(String type,Profile profile){check(type);if(profile==null)throw new NullPointerException("profile");profiles.put(type,profile);}
    private static void check(String type){if(type==null||!type.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))throw new IllegalArgumentException("projectile type");}
    public static Profile profile(String type){
        if(type==null)return HIDDEN_SHELL;
        var explicit=profiles.get(type);if(explicit!=null)return explicit;
        return defaults.computeIfAbsent(type,ClientProjectileModelsApi::defaultProfile);
    }
    private static Profile defaultProfile(String type){
        // These authored models are the currently requested shell-body exceptions.
        if(type.equals("wolfsmobs:drake_fin_he_shell")||type.equals("wolfsmobs:drake_needle"))
            return new Profile(Kind.SHELL,true,DEFAULT_LOD_DISTANCE);
        String path=type.substring(type.indexOf(':')+1);
        boolean missile=path.matches("(?:.*[/_])?missile(?:[/_].*)?")
            ||type.matches("wolfsmobs:(?:abyss_(?:essm|agm179|lrasm|vx51)|drake_(?:sm6|essm|air_essm))");
        boolean rocket=path.matches("(?:.*[/_])?rocket(?:[/_].*)?");
        Kind kind=missile?Kind.MISSILE:rocket?Kind.ROCKET:path.contains("autocannon")||path.equals("machine_gun_bullet")?Kind.AUTOCANNON:Kind.SHELL;
        return new Profile(kind,missile||rocket,DEFAULT_LOD_DISTANCE);
    }
    public static boolean enabled(String type){return profile(type).supplement();}
    /** Both native and mathematical renderers use the same eye-to-body-center distance squared. */
    public static boolean useLod(String type,double distanceSquared){
        double distance=profile(type).lodDistance();return Double.isFinite(distanceSquared)&&distanceSquared>=distance*distance;
    }
}
