package dev.sablelightoverhaul.client;
import java.util.*;
import static org.lwjgl.opengl.GL20.*;
public final class SableHeatScope {
 private static int depth;private static final Map<Integer,Integer> touched=new HashMap<>();
 private SableHeatScope(){}
 public static void enter(){depth++;}
 public static void bound(){if(depth<=0||!ThermalVision.enabled())return;int p=glGetInteger(GL_CURRENT_PROGRAM);int loc=glGetUniformLocation(p,"sloThermalBody");if(loc>=0){ThermalUniforms.scalar(p,loc,1);touched.put(p,loc);}}
 public static void exit(){if(--depth==0){for(var e:touched.entrySet())ThermalUniforms.scalar(e.getKey(),e.getValue(),0);touched.clear();}}
}
