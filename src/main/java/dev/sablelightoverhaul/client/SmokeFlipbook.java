package dev.sablelightoverhaul.client;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
/** Resource-owned texture: TextureManager handles release/reload; no per-particle or per-frame allocation. */
public final class SmokeFlipbook {
 public static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","textures/effect/thermal_smoke.png");
 public static final ResourceLocation TANK_ATLAS=ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","textures/effect/tank_smoke.png");
 public static int tankTexture(){return resourceTexture(TANK_ATLAS);}
 private static final ResourceLocation DUST_COLUMN=ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","textures/effect/dust_column_smoke.png");
 public static int dustColumnTexture(){return resourceTexture(DUST_COLUMN);}
 private static final ResourceLocation MASK=ResourceLocation.fromNamespaceAndPath("sablelightoverhaul","textures/effect/thermal_smoke_mask.png");
 public static int maskTexture(){return resourceTexture(MASK);}
 private SmokeFlipbook(){}
 /** TextureManager's cold lookup uploads and binds a SimpleTexture. A sampler supplier must not
  * overwrite gtexture (or inherit a foreign pixel-unpack buffer) while Iris is applying samplers.
  * The registered/warm lookup does not load, bind, allocate or query GL state. */
 private static int resourceTexture(ResourceLocation location){
  var manager=Minecraft.getInstance().getTextureManager();
  var loaded=manager.getTexture(location,null);
  if(loaded!=null)return loaded.getId();
  try(var ignored=new LightTileTexture.UnpackState()){
   return manager.getTexture(location).getId();
  }
 }
 public static int texture(){return resourceTexture(ATLAS);}
}
