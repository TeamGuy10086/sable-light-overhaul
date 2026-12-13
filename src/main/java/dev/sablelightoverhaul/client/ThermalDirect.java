package dev.sablelightoverhaul.client;
import static org.lwjgl.opengl.GL20.*;
/** Heat coloring on existing world draws; no geometry capture or shader-program rebinding. */
public final class ThermalDirect {
 private static boolean world;
 private static final java.util.Set<Integer> activePrograms=new java.util.HashSet<>();
 private static int hotBinds;
 private ThermalDirect(){}
 public static void beginWorld(){world=true;hotBinds=0;}
 public static void endWorld(){world=false;}
 public static int mode(){return world&&ThermalVision.enabled()?1:0;}
 public static void invalidate(int program){activePrograms.remove(program);}
 public static void clear(){world=false;activePrograms.clear();}
 public static void disable(){
  for(int p:activePrograms)if(glIsProgram(p)&&glGetProgrami(p,GL_LINK_STATUS)!=0){int loc=glGetUniformLocation(p,"sloThermalMode");if(loc>=0)ThermalUniforms.integer(p,loc,0);}
  activePrograms.clear();
 }
 public static String diagnostic(){return "world="+world+" active="+ThermalVision.enabled()+" hotBinds="+hotBinds;}
 public static void bindWorldProgram(int program){upload(program,ThermalVision.enabled()?1:0);}
 public static void bind(int program){upload(program,mode());}
 private static void upload(int program,int state){
  if(program<=0||!ThermalVision.enabled())return;
  if(glGetProgrami(program,GL_LINK_STATUS)==0)return;
  int mode=glGetUniformLocation(program,"sloThermalMode");
  if(mode>=0){ThermalUniforms.integer(program,mode,state);activePrograms.add(program);if(state!=0)hotBinds++;}
  int instanced=glGetUniformLocation(program,"sloThermalInstanced");if(instanced>=0)ThermalUniforms.scalar(program,instanced,0);
  int body=glGetUniformLocation(program,"sloThermalBody");if(body>=0)ThermalUniforms.scalar(program,body,0);
 }
 public static void instanced(int p){
  if(!ThermalVision.enabled()||p<=0)return;
  int loc=glGetUniformLocation(p,"sloThermalInstanced");if(loc>=0)ThermalUniforms.scalar(p,loc,1);
 }
 public static void body(net.minecraft.client.renderer.ShaderInstance shader,boolean on){
  if(!ThermalVision.enabled()||!world)return;
  int p=shader.getId();if(p<=0)return;
  int body=glGetUniformLocation(p,"sloThermalBody");if(body>=0)ThermalUniforms.scalar(p,body,on?1:0);
 }
}
