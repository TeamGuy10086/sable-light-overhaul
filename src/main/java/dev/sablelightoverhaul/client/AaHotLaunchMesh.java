package dev.sablelightoverhaul.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
/** Reuses the same finite gas proxy and atlas; a reserved blue-byte range selects the AA field. */
final class AaHotLaunchMesh {
 private static final Data DATA=new Data();
 private static final ResourceLocation WHITE=ResourceLocation.parse("sablelightoverhaul:volume_white");
 private AaHotLaunchMesh(){}
 static void draw(VertexConsumer out,Camera camera,Vec3 at,Vec3 axis,double length,double width,double seconds,long seed){
  if(length<.02)return;
  var atlas=(TextureAtlas)Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);var sprite=atlas.getSprite(WHITE);
  double phase=(seconds*.8)%1,shot=Math.floorMod(seed,64);
  if(MuzzleParticleLayer.proceduralGas()&&IrisCompat.premultipliedParticles())
   FlameVolumeMesh.gas(DATA.bind(out),camera,at,axis,length,width,.90f,phase,shot,false,12,(sprite.getU0()+sprite.getU1())*.5f,(sprite.getV0()+sprite.getV1())*.5f);
  else FlameVolumeMesh.render(out,camera,at,axis,length,width,.90f,seconds*3.2+shot,(sprite.getU0()+sprite.getU1())*.5f,(sprite.getU0()+sprite.getU1())*.5f,(sprite.getV0()+sprite.getV1())*.5f,(sprite.getV0()+sprite.getV1())*.5f,1f,.92f,.72f);
 }
 private static final class Data implements VertexConsumer {
  private VertexConsumer target;Data bind(VertexConsumer out){target=out;return this;}
  public VertexConsumer addVertex(float x,float y,float z){target.addVertex(x,y,z);return this;}
  public VertexConsumer setColor(int r,int g,int b,int a){target.setColor(r,g,239,a);return this;}
  public VertexConsumer setUv(float u,float v){target.setUv(u,v);return this;}
  public VertexConsumer setUv1(int u,int v){target.setUv1(u,v);return this;}
  public VertexConsumer setUv2(int u,int v){target.setUv2(u,v);return this;}
  public VertexConsumer setNormal(float x,float y,float z){target.setNormal(x,y,z);return this;}
 }
}
