#version 150
// Table dimensions: 16 columns (lobes) x active burst count.
uniform vec2 timesSeeds[16];
out vec4 color;
#ifdef AIR
uniform vec4 airInfo[16];
float hash(float x){return fract(sin(x)*13754.54);}
vec4 airborne(float clock,int mode,vec3 normal,float seed){
    float i=floor(gl_FragCoord.x);
    float a=2.4*i+.8+seed;
    float g=.09+.91*(1.-exp(-8.*clock));
    float k=max(0.,clock-.18),s=1.-exp(-.68*k);
    float y=(i+.5)/8.-1.;
    float h=sqrt(1.-y*y);
    vec3 direction=vec3(cos(a)*h,y,sin(a)*h);
    float u=hash(i+18.),v=hash(i+45.);
    float r=(.38+.43*u)*g+(.18+.81*v)*s;
    if(mod(i,5.)==1.)r*=.52;
    vec3 p=direction*r;
    p.x*=mode==4?1.26:1.08;
    p.y*=mode==1?.94:.89;
    p.y+=.15*clock+.12*s*sin(i+clock*2.);
    p.x+=.044*clock*clock;
    p.z+=.105*s*cos(i+clock*1.3);
    if(mode==2)p+=normal*(abs(dot(p,normal))*1.26+.12*g-dot(p,normal));
    float size=(.30+.19*v)*g+.11*s;
    return vec4(p,1./(size*size));
}

#endif
void main(){
    int j=int(gl_FragCoord.x);
    vec2 params=timesSeeds[int(gl_FragCoord.y)];
    float age=params.x, seed=params.y;
#ifdef AIR
    vec4 info=airInfo[int(gl_FragCoord.y)];
    if(info.w>0.){color=airborne(age,int(info.w),info.xyz,seed);return;}
#endif
    float grow=.08+.92*(1.-exp(-age*4.));
    // Differential growth begins as the initial flash cools.
    float roll=max(age-.30,0.);
    float swell=1.-exp(-.47*roll);
    float drift=.06*age+.023*roll*roll;
    float k=float(j), angle=k*2.4+seed;
    // Match the rounded per-index constants in the original unrolled loop.
    const float angles[16]=float[16](0.,73.24,2.*73.24,3.*73.24,4.*73.24,5.*73.24,6.*73.24,7.*73.24,
        8.*73.24,9.*73.24,10.*73.24,11.*73.24,12.*73.24,13.*73.24,14.*73.24,15.*73.24);
    float f=fract(sin(angles[j]+seed)*345.12);
    float u=fract(k*.618+seed);
    float phase=k*1.77+seed;
    bool flank=j<10;
    float h=flank?.14+.17*f:.36+.32*f;
    float spread=flank?.54+.33*f:.12+.36*f;
    float turn=roll*(.67+.55*u)*1.64+phase;
    float peel=smoothstep(1.6+.95*u,4.85,age);
    float run=flank?(.48+.81*f):(.10+.75*u);
    spread=spread*grow+run*(swell+.079*roll)+.14*swell*sin(turn)+.33*peel*f;
    angle+=swell*(.16*cos(turn*.68)+.13*(u-.5)*roll);
    float lift=flank?(.026+.26*u*u):(.15+.21*f);
    float y=h*grow+age*lift+.17*swell*(1.+sin(turn))+.31*swell*sin(phase)+.38*peel*(u-.2);
    vec3 pos=vec3(cos(angle)*spread,y,sin(angle)*spread);
    pos.x+=drift*(.4+.62*h);
    pos.z+=.17*swell*sin(.94*roll+phase);
    float size=(.31+.17*u)*grow+(.24+.14*f)*swell+.035*roll;
    size*=1.+.20*swell*cos(turn+1.2)-.18*peel*(1.-f);
    if(j==3 || j==8) {
        pos.xz*=1.-.57*swell;
        pos.y*=1.-.75*swell;
        size+=.25*swell;
    }
    color=vec4(pos,1./(size*size));
}
