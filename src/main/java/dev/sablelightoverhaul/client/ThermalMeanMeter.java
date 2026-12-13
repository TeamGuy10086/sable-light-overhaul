package dev.sablelightoverhaul.client;

import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.opengl.GL43.*;

/** Two small compute reductions at 5Hz. Reads every scene pixel, asynchronously returns one float. */
public final class ThermalMeanMeter {
 private static int first,second,groups,result;private static final int[] readbacks=new int[2];private static final long[] fences=new long[2];
 private static final boolean[] raw=new boolean[2];private static final float[] gains=new float[2],biases=new float[2];
 private static final long[] sequence=new long[2];private static long lastAccepted;private static int bytes;private static long next;private static boolean failed;
 public static long samples,completed;public static double lastMean;
 private ThermalMeanMeter(){}
 private static final String FIRST="""
 #version 430
 layout(local_size_x=16,local_size_y=16)in;
 layout(std430,binding=0)buffer Groups{float sums[];};
 uniform sampler2D sourceImage;uniform ivec2 imageExtent;
 shared float values[256];
 void main(){uvec2 p=gl_GlobalInvocationID.xy;uint i=gl_LocalInvocationIndex;
 values[i]=all(lessThan(p,uvec2(imageExtent)))?dot(texelFetch(sourceImage,ivec2(p),0).rgb,vec3(.2126,.7152,.0722)):0.;
 barrier();for(uint d=128u;d>0u;d>>=1u){if(i<d)values[i]+=values[i+d];barrier();}
 if(i==0u)sums[gl_WorkGroupID.y*gl_NumWorkGroups.x+gl_WorkGroupID.x]=values[0];}
 """;
 private static final String SECOND="""
 #version 430
 layout(local_size_x=256)in;
 layout(std430,binding=0)readonly buffer Groups{float sums[];};
 layout(std430,binding=1)writeonly buffer Result{float mean;};
 uniform int groupCount;uniform float pixelCount;shared float values[256];
 void main(){uint i=gl_LocalInvocationIndex;float s=0.;for(uint j=i;j<uint(groupCount);j+=256u)s+=sums[j];values[i]=s;
 barrier();for(uint d=128u;d>0u;d>>=1u){if(i<d)values[i]+=values[i+d];barrier();}if(i==0u)mean=values[0]/pixelCount;}
 """;
 private static int program(String source){int s=glCreateShader(GL_COMPUTE_SHADER),p=0;try{glShaderSource(s,source);glCompileShader(s);if(glGetShaderi(s,GL_COMPILE_STATUS)==0)throw new IllegalStateException(glGetShaderInfoLog(s));p=glCreateProgram();glAttachShader(p,s);glLinkProgram(p);if(glGetProgrami(p,GL_LINK_STATUS)==0)throw new IllegalStateException(glGetProgramInfoLog(p));return p;}catch(RuntimeException e){if(p!=0)glDeleteProgram(p);throw e;}finally{glDeleteShader(s);}}
 private static void init(){if(first!=0)return;first=program(FIRST);second=program(SECOND);groups=glGenBuffers();result=glGenBuffers();glBindBuffer(GL_SHADER_STORAGE_BUFFER,result);glBufferData(GL_SHADER_STORAGE_BUFFER,4L,GL_DYNAMIC_COPY);for(int i=0;i<2;i++){readbacks[i]=glGenBuffers();glBindBuffer(GL_COPY_WRITE_BUFFER,readbacks[i]);glBufferData(GL_COPY_WRITE_BUFFER,4L,GL_STREAM_READ);}}
 public static void sample(int texture,boolean inputRaw,float gain,float bias){
  if(!ThermalVision.enabled()||!ThermalToneController.MODEL.needsMean()||failed||texture<=0||System.nanoTime()<next)return;
  if(!GL.getCapabilities().OpenGL43){failed=true;com.mojang.logging.LogUtils.getLogger().warn("Thermal mean reduction unavailable; manual controls remain usable");return;}
  int slot=-1;for(int i=0;i<2;i++)if(fences[i]==0){slot=i;break;}if(slot<0)return;
  next=System.nanoTime()+200_000_000L;
  int active=glGetInteger(GL_ACTIVE_TEXTURE),p=glGetInteger(GL_CURRENT_PROGRAM),ssbo=glGetInteger(GL_SHADER_STORAGE_BUFFER_BINDING),cr=glGetInteger(GL_COPY_READ_BUFFER_BINDING),cw=glGetInteger(GL_COPY_WRITE_BUFFER_BINDING);
  int[] bindings={glGetIntegeri(GL_SHADER_STORAGE_BUFFER_BINDING,0),glGetIntegeri(GL_SHADER_STORAGE_BUFFER_BINDING,1)};
  long[] starts={glGetInteger64i(GL_SHADER_STORAGE_BUFFER_START,0),glGetInteger64i(GL_SHADER_STORAGE_BUFFER_START,1)},sizes={glGetInteger64i(GL_SHADER_STORAGE_BUFFER_SIZE,0),glGetInteger64i(GL_SHADER_STORAGE_BUFFER_SIZE,1)};
  glActiveTexture(GL_TEXTURE0);int oldTexture=glGetInteger(GL_TEXTURE_BINDING_2D);
  try{
   init();glBindTexture(GL_TEXTURE_2D,texture);int w=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH),h=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT);if(w<=0||h<=0)return;
   int x=(w+15)/16,y=(h+15)/16,n=Math.multiplyExact(x,y),needed=Math.multiplyExact(n,4);
   glBindBuffer(GL_SHADER_STORAGE_BUFFER,groups);if(bytes<needed){glBufferData(GL_SHADER_STORAGE_BUFFER,(long)needed,GL_DYNAMIC_COPY);bytes=needed;}
   glBindBufferBase(GL_SHADER_STORAGE_BUFFER,0,groups);glBindBufferBase(GL_SHADER_STORAGE_BUFFER,1,result);
   glUseProgram(first);glUniform1i(glGetUniformLocation(first,"sourceImage"),0);glUniform2i(glGetUniformLocation(first,"imageExtent"),w,h);glDispatchCompute(x,y,1);glMemoryBarrier(GL_SHADER_STORAGE_BARRIER_BIT);
   glUseProgram(second);glUniform1i(glGetUniformLocation(second,"groupCount"),n);glUniform1f(glGetUniformLocation(second,"pixelCount"),(float)((long)w*h));glDispatchCompute(1,1,1);glMemoryBarrier(GL_BUFFER_UPDATE_BARRIER_BIT);
   glBindBuffer(GL_COPY_READ_BUFFER,result);glBindBuffer(GL_COPY_WRITE_BUFFER,readbacks[slot]);glCopyBufferSubData(GL_COPY_READ_BUFFER,GL_COPY_WRITE_BUFFER,0,0,4);
   raw[slot]=inputRaw;gains[slot]=gain;biases[slot]=bias;fences[slot]=glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE,0);sequence[slot]=++samples;
  }catch(RuntimeException ex){failed=true;com.mojang.logging.LogUtils.getLogger().error("Thermal mean reduction disabled; retaining manual controls",ex);}
  finally{
   for(int i=0;i<2;i++){if(bindings[i]!=0&&sizes[i]>0)glBindBufferRange(GL_SHADER_STORAGE_BUFFER,i,bindings[i],starts[i],sizes[i]);else glBindBufferBase(GL_SHADER_STORAGE_BUFFER,i,bindings[i]);}
   glBindBuffer(GL_SHADER_STORAGE_BUFFER,ssbo);glBindBuffer(GL_COPY_READ_BUFFER,cr);glBindBuffer(GL_COPY_WRITE_BUFFER,cw);glUseProgram(p);glBindTexture(GL_TEXTURE_2D,oldTexture);glActiveTexture(active);
  }
 }
 public static void poll(){
  if(first==0)return;for(int i=0;i<2;i++)if(fences[i]!=0){int status=glClientWaitSync(fences[i],0,0);if(status==GL_TIMEOUT_EXPIRED)continue;
   if(status==GL_WAIT_FAILED){failed=true;glDeleteSync(fences[i]);fences[i]=0;continue;}
   int old=glGetInteger(GL_COPY_READ_BUFFER_BINDING);try(var stack=MemoryStack.stackPush()){var value=stack.mallocFloat(1);glBindBuffer(GL_COPY_READ_BUFFER,readbacks[i]);glGetBufferSubData(GL_COPY_READ_BUFFER,0,value);if(sequence[i]>lastAccepted){lastAccepted=sequence[i];lastMean=value.get(0);ThermalToneController.acceptMean(lastMean,raw[i],gains[i],biases[i]);}completed++;}finally{glBindBuffer(GL_COPY_READ_BUFFER,old);glDeleteSync(fences[i]);fences[i]=0;}
  }
 }
 public static void release(){
  for(int i=0;i<2;i++){if(fences[i]!=0)glDeleteSync(fences[i]);if(readbacks[i]!=0)glDeleteBuffers(readbacks[i]);fences[i]=0;readbacks[i]=0;}
  if(first!=0)glDeleteProgram(first);if(second!=0)glDeleteProgram(second);if(groups!=0)glDeleteBuffers(groups);if(result!=0)glDeleteBuffers(result);first=second=groups=result=bytes=0;next=0;lastAccepted=0;failed=false;
 }
}
