package dev.sablelightoverhaul.client;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL41.*;
/** Direct updates where available; preserve the current program on older native contexts. */
final class ThermalUniforms {
 private ThermalUniforms(){}
 static void integer(int program,int location,int value){
  if(GL.getCapabilities().OpenGL41){glProgramUniform1i(program,location,value);return;}
  legacyInteger(program,location,value);
 }
 static void scalar(int program,int location,float value){
  if(GL.getCapabilities().OpenGL41){glProgramUniform1f(program,location,value);return;}
  legacyScalar(program,location,value);
 }
 static void legacyInteger(int program,int location,int value){
  int previous=glGetInteger(GL_CURRENT_PROGRAM);if(previous!=program)glUseProgram(program);
  try{glUniform1i(location,value);}finally{if(previous!=program)glUseProgram(previous);}
 }
 static void legacyScalar(int program,int location,float value){
  int previous=glGetInteger(GL_CURRENT_PROGRAM);if(previous!=program)glUseProgram(program);
  try{glUniform1f(location,value);}finally{if(previous!=program)glUseProgram(previous);}
 }
}
