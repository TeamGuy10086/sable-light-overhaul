#version 150
in vec2 uv;
out vec4 color;
uniform sampler2D scene, lobeTable;
uniform sampler3D field;
uniform mat4 inverseVP;
// Uploaded in the existing back-to-front order, consumed in reverse.
uniform int burstCount;
uniform vec3 irradiance[96];
uniform vec2 opacity;
uniform bool thermal;
#ifdef AIR
uniform vec4 airInfo[16];
out float surface;
#endif
#ifdef DENSE
uniform float quality, jitterGain;
uniform float weights[16];
#endif
uniform vec4 spheres[16];
uniform vec2 timesSeeds[16];
// One shared sample budget per ray for fire, smoke and ground dust.
// Vary the interval continuously. The final partial interval is weighted
// by its own length so changing the integer loop bound cannot add a full slice.
float rayBudget(float t){
#ifdef DENSE
    float fire=quality<.5?mix(9.,15.,2.*quality):mix(15.,24.,2.*quality-1.);
    float smoke=3.+4.*quality;
    return mix(mix(fire,2.*smoke,smoothstep(.08,1.1,t)),smoke,smoothstep(1.1,3.9,t));
#else
    return 24. - 4.*smoothstep(.05,.55,t)
               - 4.*smoothstep(.55,1.45,t)
               - 4.*smoothstep(1.45,2.85,t)
               - 4.*smoothstep(2.85,4.35,t);
#endif
}
#ifdef DENSE
#ifdef ECONOMY
const int LOBES=6;
const int slots[6]=int[6](0,3,6,8,10,14);
#else
const int LOBES=10;
const int slots[10]=int[10](0,1,3,4,6,7,8,10,12,14);
#endif
#else
const int LOBES=16;
#endif
vec4 lobes[LOBES];

float noise3(vec3 p){return textureLod(field,p/64.,0.).r-.5;}
float turbulence(vec3 p){
#ifdef DENSE
#ifdef ECONOMY
    return noise3(p)*.59+noise3(p*2.13)*.32;
#else
    return noise3(p)*.55+noise3(p*2.13)*.29+noise3(p*4.31)*.16;
#endif
#else
    return noise3(p)*.54+noise3(p*2.13)*.27+noise3(p*4.31)*.14+
           noise3(p*8.67)*.075+noise3(p*17.4)*.04;
#endif
}
float shape(vec3 p){
    float d=100.;
    for(int i=0;i<LOBES;i++){
        vec3 q=p-lobes[i].xyz;
        d=min(d,dot(q,q)*lobes[i].w);
    }
    return 1.-sqrt(d);
}
vec4 march(vec3 rd, float sceneDistance, vec4 sphere, vec2 params, int row, inout float demand,
           inout float opaqueT, out float depth){
    depth=0.;
    float age=params.x, seed=params.y;
#ifdef AIR
    int form=int(airInfo[row].w);
    float life=form==1?1.78:form==2?2.32:form==3?2.12:3.05;
    if(form!=0 && age>=life)return vec4(0.);
#else
    const int form=0;
#endif
    vec3 ro=-sphere.xyz/sphere.w;
    float grow=.08+.92*(1.-exp(-age*4.));
    // Differential growth begins as the initial flash cools.
    float roll=max(age-.30,0.);
    float swell=1.-exp(-.47*roll);
    float drift=.06*age+.023*roll*roll;
    float extent=1.8*grow+1.30*swell+.21*age;
    vec3 offset=ro-vec3(drift*.6,.24*age,0);
    float b=dot(offset,rd), disc=b*b-dot(offset,offset)+extent*extent;
    if(disc<=0.)return vec4(0.);
    float nearT=max(0.,-b-sqrt(disc)), farT=min(sceneDistance/sphere.w,-b+sqrt(disc));
    if(nearT>=farT || nearT*sphere.w>=opaqueT)return vec4(0.);
    float budget=rayBudget(age);
#ifdef AIR
    if(form!=0){
#ifndef DENSE
        budget=48.;
#endif
    }
#endif
    // Share along this ray, prioritizing the front layers. Grazing hits
    // and disappearing layers spend progressively less of the shared pool.
#ifdef DENSE
    // A fading member still covers many pixels. Reduce its sample count
    // continuously before the CPU removes its row, preserving step length.
    float economy=1.-smoothstep(.28,.8,quality);
    budget*=1.-.68*economy*(1.-smoothstep(.0,.86,weights[row]));
    float share=1.-.60*smoothstep(.28,2.5,age)*smoothstep(6.,32.,demand);
#else
    float late=smoothstep(1.8,3.45,age);
    float share=1.-.62*late*smoothstep(12.,58.,demand);
#endif
    demand+=budget*smoothstep(0.,1.65,farT-nearT)*(1.-smoothstep(4.55,5.,age));
    budget*=share;
    float stride=(farT-nearT)/budget;
#ifdef DENSE
    // Partition the local volume into an upper plume, ground skirt and
    // empty caps. Preserve the original jitter lattice across boundaries.
    float trim=(1.-smoothstep(.30,.85,quality))*smoothstep(.65,1.9,age);
    float top=extent+.24*age;
    float bottom=.24*age-extent;
    float ceiling=mix(top,min(top,1.28*grow+.40*age+.43*swell),trim);
    float floorY=mix(bottom,max(bottom,-1.05*grow-.35*swell),trim);
    float dy=abs(rd.y)<1.e-6?1.e-6:rd.y;
    vec2 limits=(vec2(floorY,ceiling)-ro.y)/dy;
    float entry=min(limits.x,limits.y),exitT=max(limits.x,limits.y);
    if(farT<=entry || nearT>=exitT)return vec4(0.);
#endif
#ifdef DENSE
    // The closest point of the ray to the burst, in block units. This coordinate
    // is independent of the viewport, the scene depth and the animated radius.
    vec3 anchor=rd*dot(sphere.xyz,rd)-sphere.xyz;
    // A 2x2 footprint spans all four strata. Only the position inside each
    // stratum varies with the spatial field. Never hash the current pixel.
    vec2 parity=mod(floor(gl_FragCoord.xy)+floor(seed*vec2(3.,7.)),2.);
    // Separate consecutive depths diagonally instead of repeating them in rows.
    float stratum=2.*abs(parity.x-parity.y)+parity.x;
    // Orthogonal change of basis keeps the noise grid off the world axes.
    // Reuse the same trilinear lookup even at the higher detail setting.
    vec3 oblique=anchor-vec3(1.,2.,2.)*dot(anchor,vec3(1.,2.,2.))*(2./9.);
    float detail=smoothstep(.0,.77,quality);
    float phase=noise3(oblique*mix(4.5,10.8,detail)+seed*vec3(3.7,7.1,11.3));
    float jitter=.25*(stratum+.5+phase*mix(.73,1.,detail)*jitterGain);
#else
    vec2 tile=mod(floor(gl_FragCoord.xy),2.);
    float stratum=2.*abs(tile.x-tile.y)+tile.y;
    vec3 hash=fract(floor(gl_FragCoord.xyx*.5)*vec3(.1031,.1030,.0973)+seed);
    hash+=dot(hash,hash.yzx+33.33);
    float jitter=.25*mod(stratum+4.*fract((hash.x+hash.y)*hash.z),4.);
#endif
    for(int j=0;j<LOBES;j++){
#ifdef DENSE
        lobes[j]=texelFetch(lobeTable,ivec2(slots[j],row),0);
        lobes[j].w*=LOBES==6?.66:.81; // compensate for wider spacing
#else
        lobes[j]=texelFetch(lobeTable,ivec2(j,row),0);
#endif
    }
    vec4 sum=vec4(0);
    float ring=1.38*(1.-exp(-age*5.))+1.09*swell+.11*roll;
    float wash=1.-smoothstep(2.15,4.92,age);
    float fade=pow(1.-smoothstep(2.26,5.,age),1.42);
#ifdef DENSE
    fade*=weights[row];
#endif
#ifdef AIR
    if(form!=0){
        float amount=form==1?.046:form==2?.175:form==3?.115:.29;
        fade=pow(1.-smoothstep(.62,life,age),1.85)*mix(1.,amount,smoothstep(.18,.90,age));
    }
#endif
    vec3 sun=normalize(vec3(-.65,1.,.32));
    int count=int(ceil(budget));
    int first=0;
#ifdef DENSE
    first=max(0,int(floor((entry-nearT)/stride)));
    count=min(count,int(ceil((exitT-nearT)/stride)));
    // Inner hollow and outer vacuum around the radial dust band.
    float width=.31*grow+.18*swell;
    float inner=.789*ring-max(1.52*width,.47*swell+1.52*(.28*grow+.65*swell));
    float outer=1.111*ring+max(1.52*width,1.52*(.28*grow+.65*swell)-.47*swell);
    float cutoff=-.52+trim*(.29+.15*smoothstep(2.1,4.9,age));
#endif
    for(int i=first;i<count;i++){
        float stepSize=stride*min(1.,budget-float(i));
        // Keep the original sample lattice when the visibility limit changes.
        float t=nearT+float(i)*stride+jitter*stepSize;
        if(t*sphere.w>=opaqueT)break;
        vec3 p=ro+rd*t;
        float r=length(p.xz);
        float dust=-2.;
        float height=.12*grow+.17*swell;
        if(form==0 && wash>0. && abs(p.y-.035)<1.57*grow
#ifdef DENSE
           && r>inner && r<outer
#endif
        ){
            vec2 dir=p.xz/max(r,.001);
            float sector=noise3(vec3(dir*5.,seed));
            float finger=smoothstep(-.17,.32,sector+.38*noise3(vec3(dir*12.,seed)));
            float head=ring*(.82+.26*finger+.062*noise3(p*4.+seed));
#ifndef DENSE
            float width=.31*grow+.18*swell;
#endif
            float band=1.-length(vec2((r-head)/width,(p.y-.035)/height));
            float trail=(r-head+.47*swell)/(.28*grow+.65*swell);
            float level=.05+.49*swell*(1.-trail)+.16*swell*sin(roll*2.35+sector*7.);
            float jet=1.-length(vec2(trail,(p.y-level)/(height*1.24)));
            dust=max(band-.24*(1.-finger),jet-1.65*(1.-finger)-.65*(1.-swell));
        }
        float base=shape(p);
#ifdef DENSE
        if(max(base,dust)<cutoff)continue;
#else
        if(max(base,dust)<-.52)continue;
#endif
        // Backtrace a rolling flow in the radial/vertical plane. The bottom
        // moves outward, the rim rises and the cap folds back over itself.
        vec3 flow=p-vec3(drift*.68,.155*age,0.);
        vec2 radial=flow.xz/max(.12,length(flow.xz));
        vec2 crossPos=vec2(length(flow.xz)-(.7+.65*swell),flow.y-.34);
        float spin=-1.23*sin(roll*1.28+dot(radial,vec2(.6,.93)))*swell*exp(-dot(crossPos,crossPos)*1.24);
        float sn=sin(spin),cs=cos(spin);
        vec2 rolled=mat2(cs,sn,-sn,cs)*crossPos-crossPos;
        flow.xz+=radial*rolled.x*.58;
        flow.y+=rolled.y*.58;
        vec3 q=flow*6.8/(.6+.4*grow+.33*swell+.08*age)+seed;
        vec3 warp=q*.54+vec3(.31,-.86,.27)*roll;
        q+=vec3(noise3(warp),noise3(warp+14.),noise3(warp-11.))*(.85+.43*swell);
        float n=turbulence(q);
        float breakup=smoothstep(2.1,4.9,age);
        float smoke=smoothstep(-.09,.23,base+n*(1.52+.14*swell)-breakup*.27);
        float sand=smoothstep(-.25,.65,dust+n*2.5)*wash;
        // Uneven erosion leaves detached wisps instead of fading the whole volume uniformly.
        float erosion=smoothstep(-.32,.26,noise3(q*.23+vec3(0.,roll*.28,0.)));
        float density=smoke*(1.-.86*breakup*erosion)+sand*.52;
        if(density<.001)continue;
        vec3 lit=q+sun*.65;
    #ifdef DENSE
        float shade=.70*base-.054+.96*noise3(lit);
#else
        float shade=shape(p+sun*.14)+.84*noise3(lit)+.43*noise3(lit*2.13);
#endif
        float light=exp(-3.4*max(0.,shade+.1-.23*breakup))*smoothstep(-.25,.56,p.y+.23);
        vec3 ash=mix(vec3(.071,.077,.10)+.035*swell+.115*breakup,vec3(.63,.65,.69),light*(.55+.45*light));
        vec3 rgb=mix(ash,vec3(.46,.43,.40)+.24*light,sand/(density+.44));
        float heat=1.21-age*.61-.34*r/grow-.27*p.y+n*1.72+.17*noise3(q*.52+8.)-.24*base;
        if(form!=0)heat=1.57-age*1.28-.21*length(p)/grow-.1*p.y+n*1.72+.17*noise3(q*.52+8.)-.24*base;
        heat*=form==4 ? 0. : smoke;
        float hot=smoothstep(.02,.5,heat);
        int k=row*6;
        vec3 illumination=mix(irradiance[k],irradiance[k+1],smoothstep(0.,1.5,p.y));
        vec2 lateral=clamp(abs(p.xz),0.,1.);
        vec3 edgeX=irradiance[k+(p.x<0.?2:3)];
        vec3 edgeZ=irradiance[k+(p.z<0.?4:5)];
        illumination+=(lateral.x*(edgeX-illumination)+lateral.y*(edgeZ-illumination))/max(1.,lateral.x+lateral.y);
        rgb*=illumination;
        density*=thermal ? hot*opacity.x : mix(opacity.y,opacity.x,hot);
        rgb*=1.-.72*smoothstep(.06,.5,heat);
        rgb+=vec3(1.19,.16,.008)*smoothstep(.12,.72,heat)
             +vec3(.8,.94,.39)*smoothstep(.59,.99,heat)
             +vec3(1.4,1.2,1.)*smoothstep(.88,1.24,heat);
        if(form!=4)rgb+=opacity.x*vec3(1.,.42,.16)*exp(-age*5.-r*1.6)*2.;
        if(thermal)rgb=vec3(.68+.32*hot);
        float a=1.-exp(-density*stepSize*16.*fade);
        float visible=(1.-sum.a)*a;
        depth+=visible*t;
        sum+=visible*vec4(rgb,1.);
        if(sum.a>.97){
            opaqueT=t*sphere.w;
            break;
        }
    }
    depth*=sphere.w/max(sum.a,1e-7);
    return sum;
}
void main(){
    vec4 hit=inverseVP*vec4(uv*2.-1.,texture(scene,uv).r*2.-1.,1.);
    vec3 end=hit.xyz/hit.w;
    float sceneDistance=length(end);
    vec3 rd=normalize(end);
    // Centres give a traversal order only. A distant cloud can surround the
    // eye, even when a nearer fireball has already saturated its own ray.
    float opaqueT=sceneDistance;
    float z0=sceneDistance,z1=sceneDistance;
    vec4 front=vec4(0.),second=vec4(0.),tail=vec4(0.);
    float demand=0.;
    for(int j=burstCount-1;j>=0;--j){
        float z;
        vec4 v=march(rd,sceneDistance,spheres[j],timesSeeds[j],j,demand,opaqueT,z);
        if(v.a<=0.)continue;
        // Keep the two closest opacity-weighted surfaces in depth order.
        // More distant translucent layers share a premultiplied tail.
        if(z<z0){
            vec4 prior=front; front=v; v=prior;
            float priorZ=z0; z0=z; z=priorZ;
        }
        if(z<z1){
            tail=second+(1.-second.a)*tail;
            second=v; z1=z;
        }else tail+=(1.-tail.a)*v;
    }
#ifdef AIR
    surface=z0;
#endif
    color=front+(1.-front.a)*(second+(1.-second.a)*tail);
}
