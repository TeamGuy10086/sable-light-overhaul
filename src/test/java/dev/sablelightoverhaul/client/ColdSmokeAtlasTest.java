package dev.sablelightoverhaul.client;
import javax.imageio.ImageIO;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ColdSmokeAtlasTest {
 @Test void legacyPrefixAndTextureBudgetArePreserved()throws Exception{
  var root=Path.of("src/main/resources/assets/sablelightoverhaul/textures/effect");
  var old=ImageIO.read(root.resolve("tank_smoke.png").toFile());var atlas=ImageIO.read(root.resolve("cold_smoke_evolution.png").toFile());
  assertEquals(1056,atlas.getWidth());assertEquals(2112,atlas.getHeight());assertEquals(2L*old.getWidth()*old.getHeight()*4,1L*atlas.getWidth()*atlas.getHeight()*4);
  for(int y=0;y<1056;y++)for(int x=0;x<1056;x++)assertEquals(old.getRGB(x,y),atlas.getRGB(x,y));
 }
 @Test void fourCoherentSequencesChangeInternallyWithoutCoveragePumping()throws Exception{
  var atlas=ImageIO.read(Path.of("src/main/resources/assets/sablelightoverhaul/textures/effect/cold_smoke_evolution.png").toFile());
  for(int variant=0;variant<4;variant++){
   double previous=-1;int different=0;int[] prior=null;
   for(int frame=0;frame<16;frame++){
    int id=64+variant*16+frame,x=id%8*132+2,y=id/8*132+2;
    int[] px=atlas.getRGB(x,y,128,128,null,0,128);double coverage=0,delta=0;
    for(int i=0;i<px.length;i++){coverage+=(px[i]>>>24)/255.;if(prior!=null)delta+=Math.abs((px[i]>>>24)-(prior[i]>>>24))/255.;}
    coverage/=px.length;assertTrue(coverage>.10&&coverage<.14);
    if(previous>=0){assertEquals(previous,coverage,.002);assertTrue(delta/px.length<.04);if(!java.util.Arrays.equals(px,prior))different++;}
    previous=coverage;prior=px;
   }
   assertEquals(15,different,"each adjacent frame evolves; no static copied sequence");
  }
 }
}
