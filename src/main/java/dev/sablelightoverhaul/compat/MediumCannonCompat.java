package dev.sablelightoverhaul.compat;

import java.lang.reflect.Method;

/** Optional CBC Neo Warfare projectile queries, available without client initialization. */
public final class MediumCannonCompat {
    private static final String SHELL_TYPE =
        "riftyboi.cbcmodernwarfare.munitions.medium_cannon.AbstractMediumcannonProjectile";

    private record Access(Class<?> type, Method tracer, Method inGround) {}

    /** JVM class initialization publishes both successful and failed lookups on both logical sides. */
    private static final class Holder {
        private static final Access ACCESS = resolve();
    }

    private MediumCannonCompat() {}

    public static boolean present() {
        return Holder.ACCESS.type() != null;
    }

    public static boolean shellType(Object entity) {
        Class<?> type = Holder.ACCESS.type();
        return type != null && type.isInstance(entity);
    }

    public static boolean tracer(Object entity) {
        return flag(entity, Holder.ACCESS.tracer());
    }

    public static boolean inGround(Object entity) {
        return flag(entity, Holder.ACCESS.inGround());
    }

    private static Access resolve() {
        try {
            Class<?> type = Class.forName(SHELL_TYPE, false, MediumCannonCompat.class.getClassLoader());
            return new Access(type, method(type, "isTracer"), method(type, "isInGround"));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return new Access(null, null, null);
        }
    }

    private static Method method(Class<?> type, String name) {
        try {
            Method method = type.getMethod(name);
            return method.getReturnType() == boolean.class ? method : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return null;
        }
    }

    private static boolean flag(Object entity, Method method) {
        if (method == null || !method.getDeclaringClass().isInstance(entity)) return false;
        try {
            return Boolean.TRUE.equals(method.invoke(entity));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return false;
        }
    }
}
