#version 330

uniform mat3 view;
uniform vec3 eyeShift;
uniform vec4 rainStyle; // height, density, length, width
uniform vec3 cometStyle; // altitude, primary and secondary trail durations
uniform float rainRate;
uniform bool rainOnly,heatView;
uniform float focal,aspect,visibility;
uniform vec4 starts,ends;
uniform sampler2D paths;
vec3 camera(vec3 r){
 float y=radians(18.);
 return eyeShift+view*vec3(r.x*cos(y)-r.z*sin(y),r.y,r.x*sin(y)+r.z*cos(y));
}
vec2 screenPoint(vec3 w){
 vec3 u=camera(w);
 return vec2(0.,.5)+focal*u.xy/max(.01,u.z);
}
vec4 sampleAt(float time,int id){
 return vec4(1.,cometStyle.x,1.,1.)*textureLod(paths,vec2((8.*clamp(time,0.,120.)+.5)/961.,(float(id)+.5)/4.),0.);
}
vec4 clipPos(vec2 p){return vec4(p*vec2(2./aspect,2.)-vec2(0.,1.),1.,1.);}
uniform float t;
float h(float x){return fract(sin(x*65.138+1.41)*4375.8);}
float pulse(float a,float b,float c,float d,float x){return smoothstep(a,b,x)*(1.-smoothstep(c,d,x));}

#ifdef STRIP

out vec4 attr;
flat out int lane;
void main(){
 lane=gl_InstanceID;
 float signX=(gl_VertexID%2==0)?-1.:1.;
 float spawn=starts[lane];
 float birth=max(spawn,t-min(heatView?3.:120.,float(gl_VertexID/2)*.125));
 birth=min(birth,ends[lane]);
 if(t<spawn){gl_Position=vec4(2.,2.,2.,1.);attr=vec4(0.);return;}
 float age=max(0.,t-birth);
 vec4 v=sampleAt(birth,lane);
 vec3 cam=camera(v.xyz);
 vec2 pt=screenPoint(v.xyz);
 vec2 tangent=screenPoint(sampleAt(birth+.13,lane).xyz)-screenPoint(sampleAt(max(spawn,birth-.13),lane).xyz);
 vec2 normal=vec2(-tangent.y,tangent.x)/max(.0000001,length(tangent));
 float size=lane==0?1.:(lane==1?.48:.32);
 float width=(.006+.0021*age)*size;
 float intensity=(lane==0?1.:2.0)*v.w*smoothstep(.08,.28,cam.z)*smoothstep(spawn,spawn+.7,birth);
 intensity*=1.-smoothstep(ends[lane]-.75,ends[lane],birth);
 float edge=signX*4.*width;
 gl_Position=clipPos(pt+normal*edge*focal/max(.08,cam.z));
 attr=vec4(edge,width,birth,intensity);
}
#endif
#ifdef RIBBON
in vec4 attr;flat in int lane;out vec4 color;
float n(vec2 p){
 vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);
 float j=i.x+171.*i.y;
 return mix(mix(h(j),h(j+1.),f.x),mix(h(j+171.),h(j+172.),f.x),f.y);
}
float bell(float d,float w){float v=d/w;return exp(-v*v);}

void main(){
 float d=attr.x,w=attr.y,birth=attr.z,age=t-birth;
 if(heatView){color=vec4(vec3(visibility*min(1.,attr.w*bell(d,w*.48)*exp(-age*1.45))*(1.-smoothstep(2.,3.,age))),0.);return;}
 float z=d/w-(n(vec2(birth*.21,t*.047))-.5)*.53*smoothstep(0.,9.,age);
 float noise=.42+.66*n(vec2(birth*.51,z*2.8+t*.092))+.38*n(vec2(birth*1.96,z*6.));
 vec3 ice=vec3(.17,.62,1.25),rose=vec3(1.36,.245,.14);
 vec3 tint=lane==1?mix(rose,ice,smoothstep(0.,12.,age)):ice;
 vec3 g=tint*(.104*bell(z,2.1)+.41*bell(z,.66))*noise;
 g+=vec3(.65,.109,1.05)*bell(z+.55+.25*sin(birth*.33-t*.16),.36)*noise;
 g+=vec3(.092,.54,1.)*bell(z-.73,.21)*noise*.61;
 g+=tint*bell(d,(.0025+.00024*age)*(lane==0?1.:.52))*1.32;
 g+=vec3(1.12,1.4,1.5)*bell(d,.0013+.00004*age)*1.7*exp(-age*.09);
 float life=lane==0?52.*cometStyle.y:18.*cometStyle.z;
 color=vec4(visibility*(1.-exp(-g*attr.w*exp(-age*1.24/life)*(1.-smoothstep(.61*life,life,age))*(1.-smoothstep(99.,120.,t)))),0.);
}
#endif
#ifdef QUADS
out vec2 local;out vec3 tint;flat out float kind;
void main(){
 // Keep 560 original forward tracks and their seeds. Interleave side/rear tracks.
 int i=gl_InstanceID;
 bool shower=rainOnly || i>=2608;
 int slot=rainOnly?i:i-2608;
 bool rear=shower && (slot&1)!=0;
 float id=shower ? float(slot/2+1) : float(i+561);
 if(rear)id+=4096.;
 else if(shower && id>560.)id+=2608.;
 float a=h(id),b=h(id+731.),c=h(id+2131.),s=h(id+4411.);
 if(heatView && (shower?s<.93:i<2604)){gl_Position=vec4(2.,2.,2.,1.);return;}
 vec2 v=vec2((gl_VertexID&1)==0?-1.:1.,(gl_VertexID&2)==0?-1.:1.);
 local=v;
 vec2 p;
 if(shower){
  float cycle=3.+b*4.,time=t*rainRate/cycle+a,age=fract(time),k=id+floor(time)*571.;
  float envelope=pulse(0.,53.,78.,107.,t);
  float threshold=.029+.89*envelope;
  float strength=pulse(0.,.20,.63,1.,age)*smoothstep(c-.055,c+.055,threshold)*pulse(0.,6.,96.,110.,t);
  // Observer origin, Y up, +Z forward. Units normalized to luminous altitude.
  float az=radians(rear ? 68.+224.*h(k*1.92) : 136.*h(k*1.92)-68.);
  float el=radians(11.+(rear?76.:62.)*pow(h(k*7.19),1.36));
  float height=.84+.28*h(k+13.);
  vec3 endPoint=height*vec3(sin(az)/tan(el),rainStyle.x,cos(az)/tan(el));
  vec3 velocity=normalize(vec3(-.106,-.29,1.));
  float travel=(rear?1.35:1.)*(.36+.55*b)*clamp(.67/sin(el),.65,2.4);
  vec3 body=endPoint-velocity*((1.-age)*travel);
  vec3 past=body-velocity*min(age*travel,(heatView?.30:1.)*rainStyle.z*(.051+.168*b*b)*clamp(.7/sin(el),.65,2.7)*(.56+.44*strength));
  vec2 head=screenPoint(body),trail=screenPoint(past)-head;
  float len=length(trail);
  vec2 dir=trail/max(.00001,len);
  strength*=smoothstep(.003,.021,len)*smoothstep(.11,.33,min(camera(past).z,camera(body).z));
  p=head+trail*(v.x+.88)/1.88+vec2(-dir.y,dir.x)*v.y*rainStyle.w*(.0017+.0028*s);
  tint=mix(vec3(.098,.42,1.),vec3(.54,.75,1.),a)*strength*(.35+1.9*s);
  kind=0.;

 }else if(id<=3164.){
  int lane=c>.89?1:0;
  float birth=mix(starts[lane],ends[lane],a);
  float age=t-birth;
  vec4 v0=sampleAt(birth,lane);
  vec3 q=v0.xyz+vec3(.0009*(b-.5),.003*(b+h(id+13.)-1.),.001*(s-.5))*age;
  float opacity=pulse(0.,.32,3.,lane==0?39.+b*12.:9.,age)*v0.w*smoothstep(.1,.25,camera(q).z);
  p=screenPoint(q)+v*(.0015+.004*pow(s,5.));
  tint=(lane==0?vec3(.23,.68,1.5):vec3(1.8,.41,.20))*opacity*(.24+.8*pow(.5+.5*sin(t*(1.8+4.*b)+id),3.));
  kind=1.;
 }else{
  int lane=gl_InstanceID-2604;
  vec4 v0=sampleAt(max(starts[lane],t),lane);
  v0.w*=smoothstep(starts[lane],starts[lane]+.38,t);
  float depth=camera(v0.xyz).z;
  float scale=(lane==0?1.26:(lane==1?.58:.37))*clamp(focal/max(.1,depth),.69,1.28);
  p=screenPoint(v0.xyz)+v*.18*scale;
  tint=(lane==1?vec3(1.48,.25,.14):vec3(.17,.62,1.25))*(lane==0?1.:2.0)*v0.w*smoothstep(.08,.26,depth);
  kind=2.;
 }
 gl_Position=clipPos(p);
}
#endif
#ifdef SPARK
in vec2 local;in vec3 tint;flat in float kind;out vec4 color;
void main(){
 if(kind>1.5){
  float r=length(local);
  if(heatView){color=vec4(vec3(visibility*min(1.,max(tint.r,tint.b)*2.3*exp(-r*r*510.))),0.);return;}
  vec3 g=tint*(2.65*exp(-r*16.)+.28*exp(-r*4.3));
  g+=tint*.8*(exp(-abs(local.y)*205.-abs(local.x)*5.)+exp(-abs(local.x)*248.-abs(local.y)*13.));
  g+=vec3(2.9)*max(tint.b,tint.r)*exp(-r*r*1080.);
  color=vec4(visibility*(1.-exp(-g*(1.-smoothstep(.76,1.,r)))),0.);return;
 }
 float k=(local.x+.88)/1.88;
 float a=kind>.5?exp(-dot(local,local)*6.):
 smoothstep(-.055,.0,k)*(1.-k)*(.36*exp(-local.y*local.y*5.)+1.5*exp(-local.y*local.y*60.)+1.8*exp(-k*k*1400.-local.y*local.y*11.));
 if(heatView){color=vec4(vec3(visibility*.49*(1.-exp(-tint.b*a))),0.);return;}
 color=vec4(visibility*(1.-exp(-tint*a)),0.);
}
#endif
