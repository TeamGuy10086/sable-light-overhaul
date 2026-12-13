package dev.sablelightoverhaul.client;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfSystemProperty(named="slo.nativeStateCheck",matches="true")
class ThermalUniformsGlTest {
 private static int program(){
  int v=glCreateShader(GL_VERTEX_SHADER);glShaderSource(v,"#version 150\nvoid main(){gl_Position=vec4(0,0,0,1);}");glCompileShader(v);assertEquals(1,glGetShaderi(v,GL_COMPILE_STATUS),glGetShaderInfoLog(v));
  int f=glCreateShader(GL_FRAGMENT_SHADER);glShaderSource(f,"#version 150\nuniform int mode;uniform float body;out vec4 color;void main(){color=vec4(float(mode)*.1+body);}");glCompileShader(f);assertEquals(1,glGetShaderi(f,GL_COMPILE_STATUS),glGetShaderInfoLog(f));
  int p=glCreateProgram();glAttachShader(p,v);glAttachShader(p,f);glLinkProgram(p);assertEquals(1,glGetProgrami(p,GL_LINK_STATUS),glGetProgramInfoLog(p));glDeleteShader(v);glDeleteShader(f);return p;
 }
 @Test void nonCurrentProgramUpdatesPreserveBindingAndDoNotAliasOtherUniforms(){
  assertTrue(glfwInit());glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,3);glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,3);glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
  long window=glfwCreateWindow(16,16,"thermal-uniform-test",0,0);assertNotEquals(0,window);glfwMakeContextCurrent(window);GL.createCapabilities();
  int a=program(),b=program();
  try{
   glUseProgram(a);int mode=glGetUniformLocation(b,"mode"),body=glGetUniformLocation(b,"body");
   ThermalUniforms.legacyInteger(b,mode,2);ThermalUniforms.legacyScalar(b,body,.8f);
   assertEquals(a,glGetInteger(GL_CURRENT_PROGRAM));assertEquals(2,glGetUniformi(b,mode));assertEquals(.8f,glGetUniformf(b,body),.0001);
   assertEquals(0,glGetUniformi(a,glGetUniformLocation(a,"mode")));
   ThermalUniforms.integer(b,mode,1);ThermalUniforms.scalar(b,body,0);
   assertEquals(a,glGetInteger(GL_CURRENT_PROGRAM));assertEquals(1,glGetUniformi(b,mode));assertEquals(0,glGetUniformf(b,body),.0001);assertEquals(GL_NO_ERROR,glGetError());
  }finally{glUseProgram(0);glDeleteProgram(a);glDeleteProgram(b);GL.setCapabilities(null);glfwDestroyWindow(window);glfwTerminate();}
 }
}
