package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import dev.sablelightoverhaul.AutocannonFlightPayload;
import dev.sablelightoverhaul.api.ClientProjectileModelsApi;
import net.minecraft.world.entity.Entity;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile;
import rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile;

/** Client-only opt-in body supplementation. The old class name is retained for linkage compatibility.
 * Ordinary CBC shells/autocannons default off; missile/rocket categories default on. */
public final class CbcMathShellModels {
    private CbcMathShellModels(){}
    private static ClientLevel world;
    private static final Map<ResourceLocation,Entity> prototypes=new HashMap<>();
    private static final Set<String> unavailable=new HashSet<>();
    private record Confirmed(Vec3 from,Vec3 to,long received,int phase,boolean flak){}
    private static final Map<Long,Confirmed> confirmed=new LinkedHashMap<>();
    private static UUID session;
    private static final Set<Long> sampled=new HashSet<>();
    private static final Set<UUID> nativeVisible=new HashSet<>();
    private static final Set<UUID> supplemented=new HashSet<>();
    private static MultiBufferSource.BufferSource buffers;
    private static RenderLevelStageEvent event;
    private static boolean drew,scannedNative;
    private static Entity displaying;
    public static boolean isDisplay(net.minecraft.world.entity.Entity projectile){return displaying==projectile;}
    private static void sync(ClientLevel level){
        if(world!=level){world=level;prototypes.clear();unavailable.clear();confirmed.clear();sampled.clear();session=null;}
    }
    public static void level(ClientLevel level){sync(level);}
    static void receive(AutocannonFlightPayload payload){
        var level=Minecraft.getInstance().level;if(level==null)return;sync(level);
        if(!payload.session().equals(session)){confirmed.clear();session=payload.session();}
        for(var s:payload.segments()){
            if(s.terminal()){confirmed.remove(s.number());continue;}
            if(!ClientProjectileModelsApi.enabled(s.flak()?"createbigcannons:flak_autocannon":"createbigcannons:ap_autocannon"))continue;
            confirmed.put(s.number(),new Confirmed(s.from(),s.to(),ProjectileStreaks.visualTick(),s.phaseFifths(),s.flak()));
        }
        while(confirmed.size()>1024)confirmed.remove(confirmed.keySet().iterator().next());
    }
    public static void render(RenderLevelStageEvent stage){
        if(stage.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();sync(mc.level);if(world==null)return;
        event=stage;drew=false;sampled.clear();nativeVisible.clear();supplemented.clear();
        scannedNative=false;
        HealthbarFlightBridge.render(stage);
        long now=ProjectileStreaks.visualTick();float partial=stage.getPartialTick().getGameTimeDeltaPartialTick(false);
        confirmed.values().removeIf(row->now-row.received>3);
        for(var entry:confirmed.entrySet())if(!sampled.contains(entry.getKey())){
            var row=entry.getValue();double fraction=now==row.received?Math.clamp((partial-row.phase*.2)/Math.max(.2,1-row.phase*.2),0,1):1;
            String type=row.flak?"createbigcannons:flak_autocannon":"createbigcannons:ap_autocannon";
            if(!ClientProjectileModelsApi.enabled(type))continue;
            Vec3 at=row.from.lerp(row.to,fraction),direction=row.to.subtract(row.from);
            ProjectileStreaks.bodyFrame(Long.MAX_VALUE-entry.getKey(),type,at,direction);
            draw(type,null,at,direction,partial,true);
        }
        if(ClientProjectileModelsApi.enabled("createbigcannons:ap_autocannon"))PhalanxBurstClient.forEachBody(world,partial,(id,from,to)->{
            ProjectileStreaks.bodyFrame(id,"createbigcannons:ap_autocannon",to,to.subtract(from));
            draw("createbigcannons:ap_autocannon",null,to,to.subtract(from),partial,true);
        });
        // A loaded native missile can exceed its renderer's ordinary distance limit without a math carrier.
        var eye=stage.getCamera().getPosition();
        int nativeBudget=128;
        for(var entity:world.entitiesForRendering()){
            String type=BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
            if(entity.isRemoved()||unavailable.contains(type)||supplemented.contains(entity.getUUID())||dev.sablelightoverhaul.HostileShellPayload.Model.forType(type)!=null||!ClientProjectileModelsApi.enabled(type))continue;
            if(mc.getEntityRenderDispatcher().shouldRender(entity,stage.getFrustum(),eye.x,eye.y,eye.z))continue;
            var at=entity.getPosition(partial);
            if(!stage.getFrustum().isVisible(entity.getBoundingBox()))continue;
            try{drawEntity(entity,at,partial,false);}catch(RuntimeException|LinkageError failure){unavailable(type,failure);}
            if(--nativeBudget==0)break;
        }
        if(drew)buffers.endBatch();event=null;
    }
    public static void managed(long number){if(event!=null)sampled.add(number);}
    /** Called only by the lazily resolved Healthbar adapter while this render scope is active. */
    public static void sample(long number,String type,UUID carrier,Vec3 position,Vec3 velocity,float partial,boolean tracer){
        if(event==null)return;
        sampled.add(number);draw(type,carrier,position,velocity,partial,tracer);
    }
    private static boolean nativeVisible(UUID carrier){
        if(carrier==null)return false;
        if(!scannedNative){
            scannedNative=true;var mc=Minecraft.getInstance();var eye=event.getCamera().getPosition();
            for(var e:world.entitiesForRendering())if(ClientProjectileModelsApi.enabled(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString())&&!e.isRemoved()
                &&(!(e instanceof AbstractAutocannonProjectile)||(!HealthbarFlightBridge.owns(e.getUUID())&&!ProjectileStreaks.active(e.getId())))
                &&mc.getEntityRenderDispatcher().shouldRender(e,event.getFrustum(),eye.x,eye.y,eye.z))nativeVisible.add(e.getUUID());
        }
        return nativeVisible.contains(carrier);
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static void draw(String type,UUID carrier,Vec3 position,Vec3 velocity,float partial,boolean tracer){
        if(event==null||unavailable.contains(type)||dev.sablelightoverhaul.HostileShellPayload.Model.forType(type)!=null||!ClientProjectileModelsApi.enabled(type)||velocity.lengthSqr()<1e-8||nativeVisible(carrier))return;
        if(!event.getFrustum().isVisible(new AABB(position,position).inflate(2)))return;
        var mc=Minecraft.getInstance();var id=ResourceLocation.tryParse(type);if(id==null)return;
        try{
        var display=prototypes.computeIfAbsent(id,key->{
            var entityType=BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElse(null);
            var entity=entityType==null?null:entityType.create(world);
            return entity;
        });
        if(display==null)return;
        // Native tracer renderers contain their own luminous strip/flare. SLO already owns that part.
        if(display instanceof AbstractBigCannonProjectile big)big.setTracer(ItemStack.EMPTY);
        if(display instanceof AbstractAutocannonProjectile auto)auto.setTracer(false);
        if(display instanceof AbstractCannonProjectile shell)shell.setOrientation(velocity.normalize());
        display.setYRot((float)Math.toDegrees(Math.atan2(velocity.x,velocity.z)));
        display.setXRot((float)Math.toDegrees(Math.atan2(velocity.y,Math.hypot(velocity.x,velocity.z))));
        display.yRotO=display.getYRot();display.xRotO=display.getXRot();
        display.setDeltaMovement(velocity);display.setPos(position);
        display.xOld=position.x;display.yOld=position.y;display.zOld=position.z;
        drawEntity(display,position,partial,tracer);
        if(carrier!=null)supplemented.add(carrier);
        }catch(RuntimeException|LinkageError failure){unavailable(type,failure);}
    }
    private static void unavailable(String type,Throwable failure){
        if(unavailable.add(type))com.mojang.logging.LogUtils.getLogger().warn("SLO model supplement unavailable for {}; retain its owning renderer (specialized model metadata may be required)",type,failure);
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static void drawEntity(Entity display,Vec3 position,float partial,boolean tracer){
        var mc=Minecraft.getInstance();
        if(buffers==null)buffers=MultiBufferSource.immediate(new ByteBufferBuilder(16384));
        var pose=event.getPoseStack();var eye=event.getCamera().getPosition();pose.pushPose();
        try{
            pose.translate(position.x-eye.x,position.y-eye.y,position.z-eye.z);
            int light=tracer?LightTexture.FULL_BRIGHT:world.hasChunkAt(BlockPos.containing(position))?LevelRenderer.getLightColor(world,BlockPos.containing(position)):LightTexture.pack(0,15);
            net.minecraft.client.renderer.entity.EntityRenderer renderer=mc.getEntityRenderDispatcher().getRenderer(display);
            displaying=display;renderer.render(display,0,partial,pose,buffers,light);drew=true;
        }finally{displaying=null;pose.popPose();}
    }
}
