package dev.sablelightoverhaul;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import static org.junit.jupiter.api.Assertions.*;

class NativeImpactCompatibilityTest {
    @Test void nativeImpactChainHasNoHealthbarOrShipDirectionDependency() throws IOException {
        for(String name : new String[]{
            "client/ApSparks", "client/ImpactParticle", "effects/BlockHitDispatch", "mixin/BlockHitEffectMixin"}) {
            byte[] code=Files.readAllBytes(Path.of("build/classes/java/main/dev/sablelightoverhaul/"+name+".class"));
            String pool=new String(code,StandardCharsets.ISO_8859_1);
            assertFalse(pool.contains("dev/sablehealthbar/"),name);
            if(name.equals("client/ApSparks")) {
                assertFalse(pool.contains("renderPose"));
                assertFalse(pool.contains("transformDirection"));
                assertFalse(pool.contains("queryIntersecting"));
            }
        }
        assertTrue(Files.readString(Path.of("src/main/resources/sablelightoverhaul.mixins.json"))
            .contains("BlockHitEffectMixin"));
    }

    @Test void cbcNativeAutocannonStillProducesThePacketConsumedByOurHook() throws IOException {
        boolean[] contracts=new boolean[2];
        try(var jar=new JarFile("libs/cbc.jar")) {
            byte[] code=jar.getInputStream(jar.getJarEntry(
                "rbasamoyai/createbigcannons/munitions/autocannon/AbstractAutocannonProjectile.class")).readAllBytes();
            new ClassReader(code).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] errors) {
                    if(!name.equals("calculateBlockPenetration"))return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override public void visitMethodInsn(int opcode,String owner,String name,String desc,boolean itf) {
                            if(owner.endsWith("/ClientboundPlayBlockHitEffectPacket")&&name.equals("<init>"))contracts[0]=true;
                            if(owner.endsWith("/CBCUtils")&&name.equals("getSurfaceNormalVector"))contracts[1]=true;
                        }
                    };
                }
            },ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
        }
        assertTrue(contracts[0],"Native autocannon must publish block-hit effects");
        assertTrue(contracts[1],"Native impact direction uses CBC's transformed surface normal");
    }
}

