#version 330 core
in vec2 coord;
out vec4 result;
uniform vec4 lobes[12];
uniform float phase;
uniform float seed;
float hash3(vec3 p){p=fract(p*.1031);p+=dot(p,p.yzx+33.33);return fract((p.x+p.y)*p.z);}
float noise3(vec3 p){vec3 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);
return mix(mix(mix(hash3(i),hash3(i+vec3(1,0,0)),f.x),mix(hash3(i+vec3(0,1,0)),hash3(i+vec3(1,1,0)),f.x),f.y),mix(mix(hash3(i+vec3(0,0,1)),hash3(i+vec3(1,0,1)),f.x),mix(hash3(i+vec3(0,1,1)),hash3(i+vec3(1)),f.x),f.y),f.z);}
float field(vec3 p,out vec3 gradient){
 float sum=0.;gradient=vec3(0);
 for(int i=0;i<12;i++){vec3 d=p-lobes[i].xyz;float r=lobes[i].w;float w=exp(-3.4*dot(d,d)/(r*r));sum+=w;gradient+=(-6.8/(r*r))*d*w;}
 float n=.74+.26*noise3(p*7.+vec3(seed,phase*.35,seed*.37));
 return sum*.70*n;
}
void main(){
 vec2 p=coord;vec3 light=normalize(vec3(-.62,.78,.50));float trans=1.;float premul=0.,depth=0.,cavity=0.;
 const int STEPS=24;const float ds=2.1/float(STEPS);
 for(int i=0;i<STEPS;i++){
  vec3 q=vec3(p,1.05-(float(i)+.5)*ds);vec3 grad;float density=field(q,grad);
  if(density<.008)continue;
  vec3 dummy;float shadow=field(q+light*.18,dummy)*.22+field(q+light*.43,dummy)*.30+field(q+light*.78,dummy)*.20;
  float visibility=exp(-shadow*3.6);
  vec3 normal=normalize(-grad+vec3(0,0,.0001));float diffuse=max(0.,dot(normal,light));
  // Large coherent shadow pockets and readable broad shoulders, before pixel-size noise.
  float shade=.27+1.48*visibility*(.40+.60*diffuse);
  float a=1.-exp(-density*ds*7.0);float w=trans*a;
  premul+=shade*w;depth+=(q.z*.45+.5)*w;cavity+=visibility*w;trans*=1.-a;
  if(trans<.008)break;
 }
 float support=(1.-smoothstep(.87,1.,abs(p.x)))*(1.-smoothstep(.87,1.,abs(p.y)));
 result=vec4(premul,cavity,depth,1.-trans)*support;
}
