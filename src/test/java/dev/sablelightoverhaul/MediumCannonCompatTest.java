package dev.sablelightoverhaul;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import static org.junit.jupiter.api.Assertions.*;

class MediumCannonCompatTest {
    private static final String ADAPTER = "dev.sablelightoverhaul.compat.MediumCannonCompat";
    private static final String SHELL =
        "riftyboi.cbcmodernwarfare.munitions.medium_cannon.AbstractMediumcannonProjectile";

    /** Only Java platform classes, the adapter and an optional stub exist in this server-like loader. */
    private static final class ServerLoader extends ClassLoader {
        final boolean installed, missingGround, throwing;
        int shellLookups;
        ServerLoader(boolean installed, boolean missingGround, boolean throwing) {
            super(ClassLoader.getPlatformClassLoader());
            this.installed = installed; this.missingGround = missingGround; this.throwing = throwing;
        }
        @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
            if (name.equals(SHELL)) {
                shellLookups++;
                if (!installed) throw new ClassNotFoundException(name);
                byte[] bytes = shellBytes(missingGround, throwing);
                return defineClass(name, bytes, 0, bytes.length);
            }
            if (name.equals(ADAPTER) || name.startsWith(ADAPTER + "$")) {
                try {
                    byte[] bytes = resource(name.replace('.', '/') + ".class");
                    return defineClass(name, bytes, 0, bytes.length);
                } catch (IOException e) { throw new ClassNotFoundException(name, e); }
            }
            throw new ClassNotFoundException(name); // includes every Minecraft/NeoForge/client class
        }
    }

    private static byte[] resource(String path) throws IOException {
        try (InputStream in = MediumCannonCompatTest.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IOException(path);
            return in.readAllBytes();
        }
    }

    private static byte[] shellBytes(boolean missingGround, boolean throwing) {
        ClassWriter w = new ClassWriter(0);
        String owner = SHELL.replace('.', '/');
        w.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, owner, null, "java/lang/Object", null);
        for (String f : new String[]{"traced", "landed"})
            w.visitField(Opcodes.ACC_PUBLIC, f, "Z", null, null).visitEnd();
        MethodVisitor c = w.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        c.visitCode(); c.visitVarInsn(Opcodes.ALOAD, 0);
        c.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        c.visitInsn(Opcodes.RETURN); c.visitMaxs(1, 1); c.visitEnd();
        for (String method : new String[]{"isTracer", "isInGround"}) {
            if (missingGround && method.equals("isInGround")) continue;
            MethodVisitor m = w.visitMethod(Opcodes.ACC_PUBLIC, method, "()Z", null, null);
            m.visitCode();
            if (throwing) {
                m.visitTypeInsn(Opcodes.NEW, "java/lang/IllegalStateException"); m.visitInsn(Opcodes.DUP);
                m.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/IllegalStateException", "<init>", "()V", false);
                m.visitInsn(Opcodes.ATHROW); m.visitMaxs(2, 1);
            } else {
                m.visitVarInsn(Opcodes.ALOAD, 0);
                m.visitFieldInsn(Opcodes.GETFIELD, owner, method.equals("isTracer") ? "traced" : "landed", "Z");
                m.visitInsn(Opcodes.IRETURN); m.visitMaxs(1, 1);
            }
            m.visitEnd();
        }
        w.visitEnd(); return w.toByteArray();
    }

    private static boolean query(Class<?> adapter, String method, Object entity) throws Exception {
        return (boolean) adapter.getMethod(method, Object.class).invoke(null, entity);
    }

    @Test void dedicatedQueriesWorkBeforeAnyClientOrModBootstrapAndFollowLiveFlags() throws Exception {
        var loader = new ServerLoader(true, false, false);
        Class<?> adapter = loader.loadClass(ADAPTER), shell = loader.loadClass(SHELL);
        Object shot = shell.getConstructor().newInstance();
        assertTrue(query(adapter, "shellType", shot));
        assertFalse(query(adapter, "tracer", shot));
        shell.getField("traced").setBoolean(shot, true);
        assertTrue(query(adapter, "tracer", shot));
        assertFalse(query(adapter, "inGround", shot));
        shell.getField("landed").setBoolean(shot, true);
        assertTrue(query(adapter, "inGround", shot));
        for (String method : new String[]{"shellType", "tracer", "inGround"}) {
            assertFalse(query(adapter, method, null));
            assertFalse(query(adapter, method, new Object()));
        }
    }

    @Test void absentAddonIsSafeAndFailedTypeLookupIsCached() throws Exception {
        var loader = new ServerLoader(false, false, false); Class<?> adapter = loader.loadClass(ADAPTER);
        for (int i = 0; i < 20; i++) for (String method : new String[]{"shellType", "tracer", "inGround"})
            assertFalse(query(adapter, method, new Object()));
        assertEquals(1, loader.shellLookups);
    }

    @Test void missingMethodDoesNotDisableTheOtherQuery() throws Exception {
        var loader = new ServerLoader(true, true, false); Class<?> adapter = loader.loadClass(ADAPTER);
        Class<?> shell = loader.loadClass(SHELL); Object shot = shell.getConstructor().newInstance();
        shell.getField("traced").setBoolean(shot, true);
        assertTrue(query(adapter, "shellType", shot)); assertTrue(query(adapter, "tracer", shot));
        assertFalse(query(adapter, "inGround", shot));
    }

    @Test void brokenOptionalMethodFailsClosedWithoutThrowingIntoServerTick() throws Exception {
        var loader = new ServerLoader(true, false, true); Class<?> adapter = loader.loadClass(ADAPTER);
        Object shot = loader.loadClass(SHELL).getConstructor().newInstance();
        assertTrue(query(adapter, "shellType", shot));
        assertFalse(query(adapter, "tracer", shot)); assertFalse(query(adapter, "inGround", shot));
    }

    @Test void serverFeedCallsCommonQueriesDirectly() throws Exception {
        Set<String> calls = new HashSet<>();
        new ClassReader(resource("dev/sablelightoverhaul/TracerFeed.class")).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                        if (owner.equals("dev/sablelightoverhaul/ClientHooks"))
                            fail("Server feed still relies on client callbacks: " + name);
                        if (owner.equals(ADAPTER.replace('.', '/'))) calls.add(name);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        assertEquals(Set.of("shellType", "inGround", "tracer"), calls);
    }
}
