#version 150
uniform sampler3D field;
uniform sampler2D scene,titanTerrain;
uniform mat4 inverseVP;
uniform vec3 eye;
uniform float age,hdrDay,screenStrength;

uniform bool thermal;
const bool clearing=true;
in vec2 uv;
out vec4 color;
const vec3 key=vec3(-.67,.62,-.4);
const vec3 warm=vec3(1.,.45,.16);
float fireRadius,plumeMix,flowTime;
float t,day,flash,heat,cy,rad,stem,thick,fringe,fade,top;
uniform vec4 rolls[24];
// Keep the analytic inverse in sync with TitanTiming.arrival.
const float INITIAL=170., FINAL=85., REACH=1000.;
const float DECEL=(INITIAL*INITIAL-FINAL*FINAL)/(2.*REACH);
const float TRAVEL_TIME=2.*REACH/(INITIAL+FINAL);
// Longest surviving patch, measured from local front passage.
const float WAKE_SCALE=1.5;
const float WAKE_MAX=1.175*WAKE_SCALE;
const float WAKE_END=TRAVEL_TIME+9.4/1.30*WAKE_MAX;
float waveArrival(float r){
    return 2.*r/(INITIAL+sqrt(max(FINAL*FINAL,INITIAL*INITIAL-2.*DECEL*r)));
}
uniform vec3 flowClock;
float sat(float a){return clamp(a,0.,1.);}
float sq(float a){return a*a;}
float noise(vec3 p){return textureLod(field,p/64.,0.).r-.5;}
float fb(vec3 p){
    return noise(p)+.53*noise(p.yzx*2.07+9.)+.27*noise(p.zxy*4.27)+.135*noise(p*8.43+17.)+.065*noise(p*17.1);
}
float hash(vec2 p){return fract(52.982*fract(dot(p,vec2(.06711,.00584))));}
float smoothMin(float a,float b,float k){
    float u=max(k-abs(a-b),0.)/k;
    return min(a,b)-.25*k*u*u;
}
// Local visual clock: no writes to the world's time or the weather simulation.
void event(){
    t=max(age,0.);
    float start=smoothstep(0.,.11,t);
    // Match TitanTiming. The front, ascent and dissolution keep real time.
    flowTime=1.30*t;
    float exposureTime=t/1.30;
    flash=smoothstep(0.,.11,exposureTime)*smoothstep(.30,.52,exposureTime)*exp(-1.75*exposureTime);
    float inside=1.-smoothstep(500.,1000.,length(eye-vec3(0,7,0)));
    day=smoothstep(.30,.52,exposureTime)*inside*(1.-smoothstep(1.4,8.,exposureTime));
    heat=start*(1.-smoothstep(3.,26.,t));
    float climb=max(0.,t-.045);
    float rise=1.-exp(-.065*climb-.405*(1.-exp(-.48*climb)));
    cy=12.+300.*rise+max(0.,t-25.)*.62;
    rad=4.+80.*(1.-exp(-1.15*t))+113.*rise+.7*max(t-34.,0.);
    thick=rad*(.91-.59*rise);
    stem=rad*mix(.12,.225,rise);
    // Widen only the cap, keeping the axial thickness and column independent.
    rad+=89.*(1.-exp(-1.6*t))*(1.-smoothstep(2.,15.,t));

    // Keep the ignition independent of shock travel and of the viewer.
    float growth=1.-exp(-22.*t);
    plumeMix=smoothstep(.44,.72,t);
    fireRadius=6.+41.*growth+45.*t;
    cy=mix(3.+21.*growth+34.*t,cy,plumeMix);
    rad=mix(fireRadius,rad,plumeMix);
    thick=mix(fireRadius,thick,plumeMix);
    float elapsed=clamp(t,0.,TRAVEL_TIME);
    fringe=min(REACH,elapsed*(INITIAL-.5*DECEL*elapsed));
    fade=1.-smoothstep(56.,105.,t);
    top=cy+thick*1.98;
}
// Backtrace a full rotation in radial/vertical coordinates. Positive phase
// means material moves up the inside of the ring and down the outside.
mat2 turn(float a){
    return mat2(cos(a),sin(a),-sin(a),cos(a));
}
// Two transient, soft shelves inside the opening in the weather deck.
float shelf(vec3 p,float r,float layer){
    float u=sat((t-3.-layer*2.6)/24.);
    float strength=smoothstep(0.,.22,u)*(1.-smoothstep(19.+layer*5.,38.+layer*5.,t));
    float radius=(560.-layer*105.)*u*(2.-u)+48.;
    float width=32.+u*62.;
    vec2 local=vec2((r-radius)/width,(p.y-289.-layer*101.-u*66.)/(10.+7.*u));
    if(strength<=0. || abs(local.x)>1.6 || abs(local.y)>2.8)return 0.;
    vec3 v=vec3(p.xz/max(r,1.)*4.,u);
    local.y+=.43*local.x+.84*noise(v)+.37*noise(v*3.);
    vec3 flow=vec3(p.xz*.011,local.y*.46-u);
    strength*=smoothstep(-.27,.37,.10+fb(flow)+.38*noise(v*3.));
    local.x+=.48*noise(v.yzx+4.);
    return strength*(1.-smoothstep(.14,1.25,length(local)))*smoothstep(.77,1.08,r/rad);
}
float plumeShape(vec3 p,out float glow,out float capY){
    float y=p.y;
    float roll=smoothstep(1.,11.,t);
    float rel=y/max(20.,cy);



    vec3 q=p-vec3(0,cy,0);
    float r=length(q.xz);
    vec2 dir=q.xz/max(.001,r);
    float a=atan(q.z,q.x+.00001);
    float rim=.655+.015*sin(5.*a+.19*flowTime)+.012*cos(8.*a-.13*flowTime);
    vec2 ring=vec2(r-rim*rad,q.y+.07*thick);
    capY=q.y/thick;
    float inset=roll*(1.-smoothstep(.05,.75,r/rad));
    float core=length(vec2(r/rad,capY-.59*inset))-1.;
    float ridge=length(ring/vec2(.37*rad,.86*thick))-.95;
    float cap=mix(core,smoothMin(core+.06,ridge,.24),roll)*thick;
    // The two staggered families of billows rotate at independent rates.
    // Sample both neighbours on each side, never jump to a single sector.
    if(roll>0. && capY> -1.8 && r>.08*rad){
        int sector=int(floor(a*(12./6.2831853)))+12;
        vec3 local=vec3(q.x/rad,capY,q.z/rad);
        float lobe=4.;
        for(int j=-2;j<=2;j++){
            int k=2*((sector+j)%12);
            for(int m=0;m<2;m++){
                vec4 b=rolls[k+m];
                vec3 v=(local-b.xyz)*vec3(rad/thick,1.,rad/thick);
                lobe=smoothMin(lobe,length(v)-b.w,.20);
            }
        }
        float mask=roll*smoothstep(-1.8,-1.24,capY)*smoothstep(.08,.26,r/rad);
        cap=mix(cap,smoothMin(cap,lobe*thick,.34*thick),mask);
    }
    // Separate rising pulses, varying width, lateral motion and age.
    float lift=flowClock.y;
    float wave=(y-lift)*.061;
    float pulse=sin(wave)+.47*sin(1.71*wave+.37*flowTime+1.9);
    vec2 axis=p.xz-stem*vec2(.21*sin(.6*wave),.18*cos(.79*wave+1.));
    float stemWidth=stem*(.69+.07*pulse+.66*pow(sat(rel),4.)+.80*exp(-y*.025));
    float column=max(length(axis)-stemWidth,y-cy);
    column+=smoothstep(59.,98.,t)*(109.+10.*sin(.033*y+.12*t));
    float root=length(vec2(length(p.xz)*.52,y-6.))-min(49.,rad*.53);
    root+=smoothstep(43.,78.,t)*64.;
    float sdf=smoothMin(cap,smoothMin(column,root,19.),min(32.,rad*.34));
    glow=0.;
    float crown=smoothstep(-1.78,-.68,capY);
    float size=mix(stem,thick,crown);
    if(sdf>size*1.12+10.)return sdf;
    float phi=flowClock.x+.16*sin(3.*a+.24*flowTime)+.12*cos(5.*a-.19*flowTime);
    vec2 back=turn(phi)*ring;
    // Avoid the polar singularity when a billow rotates underneath.
    // Keep the tangent dimension at a finite scale across the full turn.
    vec3 rotor=vec3(dir.x*(rim*rad+back.x*.64),back.y,dir.y*(rim*rad+back.x*.64));
    rotor=rotor*1.95/max(thick,5.)+vec3(16.,8.,5.);
    // Blend densities rather than stretched coordinates where the rising
    // column fans into the rotating cap. No periodic resets on seek.
    vec3 jet=vec3(axis.x,y-lift,axis.y)/29.;
    jet.xz=turn(.19*sin(wave*.73)+.076*flowTime)*jet.xz;
    vec3 dome=q/max(thick,6.)*1.94;
    dome.xz*=1.-.24*sin(flowClock.z-.92*capY);
    dome.y-=flowClock.z;
    float curl=roll*smoothstep(.18,.60,r/rad);

    float n,detail;
    vec3 f=rotor+.45*vec3(noise(rotor*1.27),noise(rotor.zxy+22.),noise(rotor.yzx+47.));
    vec3 eddy=q*2.6/max(thick,7.)+13.;
    eddy.y-=.5*flowClock.z;
    eddy+=.41*vec3(noise(eddy.zxy),noise(eddy.yxz-.065*flowTime),noise(eddy+.13*flowTime));
    n=.74*fb(f)+.49*fb(eddy);
    detail=.56*fb(f*3.42+vec3(.09*flowTime,-.11*flowTime,.02*flowTime))+.66*fb(eddy*2.64);
    if(curl<.999 || crown<.999){
        float base=fb(dome),fine=fb(dome*3.61+vec3(.12*flowTime,0.,0.));
        n=mix(base,n,curl);
        detail=mix(fine,detail,curl);
        if(crown<.999){
            n=mix(fb(jet),n,crown);
            detail=mix(fb(jet*3.52+vec3(0.,-.13*flowTime,0.)),detail,crown);
        }
    }
    glow=heat*sat(1.02-.044*t+1.18*detail+.73*n-.31*abs(capY)-.24*roll);
    // Break the amber lining into pockets as the crown darkens.
    float pocket=sat(.59+1.22*detail+.81*n);
    float under=exp(-sq((capY+.82)/.5))*smoothstep(.1,.44,r/rad);
    float throat=exp(-sq((capY+1.08)/1.08))*(1.-smoothstep(.25,.59,r/rad));
    float ember=smoothstep(4.,13.,t)*(1.-smoothstep(18.,42.,t));
    glow=max(glow,ember*(.12+.77*pocket)*max(under,throat*.67));
    // Keep the outer envelope tied to broad, coherent eddies. Small detail
    // affects the shaded interior and emissive channels much more than the rim.
    float late=1.-fade;
    float coarse=.63*noise(f*.69)+.37*noise(eddy*.57);
    float boundary=mix(.47*n,.34*coarse+.23*n,crown);
    float interior=smoothstep(.0,.32,-sdf/max(1.,size));
    float ripple=mix(.11,.048,crown)+.115*interior+.07*late;
    sdf+=size*(boundary+ripple*detail+(.94+.31*noise(p*.016+vec3(0,-.06*t,0)))*late);
    return sdf;
}
float shape(vec3 p,out float glow,out float capY){
    if(plumeMix>=1.)return plumeShape(p,glow,capY);
    vec3 q=(p-vec3(0.,cy,0.))/fireRadius;
    // Rising plasma cells shear across the expanding surface.
    vec3 flow=q*2.35+vec3(4.,-3.7*t,7.);
    float fold=fb(flow+.29*sin(flow.yzx*1.63+7.*t));
    float fine=noise(q*10.+fold*1.8+vec3(2.,-8.,1.)*t);
    float ball=(length(q)-1.+.083*fold+.026*fine)*fireRadius;
    glow=sat(.55-.61*fold+.29*fine+.09*sin(24.*t+fold*6.));
    capY=q.y;
    if(plumeMix==0.)return ball;
    float g,h;
    float cloud=plumeShape(p,g,h);
    glow=mix(glow,g,plumeMix);
    capY=mix(capY,h,plumeMix);
    return mix(ball,cloud,plumeMix);
}
vec3 ashLight(float sun,float ao,float capY){
    // Keep the white-hot view independent of the visible soot palette.
    if(!thermal){
        float keyLight=sun*(.19+.81*ao);
        return mix(vec3(.012,.012,.014),vec3(.124,.123,.132),keyLight)
            *(.75+.35*sat(.6+capY)+.35*day);
    }
    return mix(vec3(.045,.049,.066),vec3(.40,.43,.51),sun*(.19+.81*ao))*(.71+.49*sat(.6+capY)+day);
}
// Short-lived advected cells within the local dust front, no particle objects.
// Traverse cells along the scene ray so that a thin chip cannot skip a march step.
float sweptChip(vec3 ray,float stop,float elapsed,float range,bool mote,float ground){
    vec2 axis=eye.xz/max(.01,range);
    float a=max(0.,elapsed+.12);
    float travel=14.*a+10.*(1.-exp(-3.*a));
    vec3 drift=vec3(axis.x*travel,3.2*a-1.65*a*a,axis.y*travel);
    if(mote)drift=vec3(.32*sin(t*1.4),.29*t,.23*cos(t*1.8))+vec3(axis.x,0.,axis.y)*(.73*t);
    float cellSize=mote?.61:1.48;
    vec3 o=(eye-drift)/cellSize;
    vec3 cell=floor(o);
    vec3 inc=sign(ray);
    vec3 stride=cellSize/max(abs(ray),vec3(1e-6));
    vec3 crossing=(.5+inc*(.5-fract(o)))*stride;
    for(int j=0;j<18;j++){
        vec3 keys=fract(cell*vec3(.1031,.1030,.0973));
        keys+=dot(keys,keys.yxz+33.33);
        vec3 rnd=fract((keys.xxy+keys.yzz)*keys.zyx);
        vec3 delta=(cell+.18+.64*rnd-o)*cellSize;
        if(mote)delta+=.091*sin(6.28*rnd.yzx+t*(2.+rnd.zxy*3.));
        float at=dot(delta,ray);
        if(at>(mote?.62:1.) && at<stop && (mote || eye.y+delta.y>ground+.06)){
            vec3 off=delta-ray*at;
            float spin=fract(dot(rnd,vec3(29.,73.,53.)));
            float size=.028+.097*spin*spin;
            if(mote){
                float radius=.004+.009*spin*spin;
                float weight=1.-smoothstep(.34*radius,radius+.0014*at,length(off));
                if(weight>0.)return weight*smoothstep(.62,1.35,at)*(1.-smoothstep(3.,5.,at))*(rnd.x>.56?1.:-1.);
            }else if(dot(off,off)<size*size*2.5){
                off.xz=turn(6.28*rnd.x+a*(4.+13.*spin))*off.xz;
                off.xy=turn(6.28*rnd.z-a*9.)*off.xy;
                if(max(abs(off.x)*.82,max(abs(off.y)*1.65,abs(off.z)*1.18))<size)return at;
            }
        }
        float next=min(crossing.x,min(crossing.y,crossing.z));
        if(next>=stop)break;
        vec3 stepAxis=step(crossing,vec3(next));
        cell+=inc*stepAxis;
        crossing+=stride*stepAxis;
    }
    return mote?0.:-1.;
}
vec4 integrate(vec3 d,float farT){
    float jitter=hash(gl_FragCoord.xy);
    vec3 acc=vec3(0.);
    float trans=1., nearby=0.;
    float range=length(eye.xz);
    vec4 eyeFloor=textureLod(titanTerrain,vec2(atan(eye.z,eye.x+1e-6)/6.2831853+.5/256.,(range/8.+.5)/128.),0.);
    float eyeTravel=range;
    float u=t-waveArrival(eyeTravel);
    float gust=smoothstep(-.12,.09,u)*(1.-smoothstep(.68,1.65,u));
    float chip=-1.;
    if(!thermal && gust>0. && plumeMix>0. && range>1. && range<1000. && eye.y-eyeFloor.r<96. && farT>1.)
        chip=sweptChip(d,min(farT,13.),u,range,false,eyeFloor.r);
    float occlusion=0., localDust=0.;
    float end=min(farT,2450.);
    if(d.y<0.)end=min(end,(eye.y+512.)/(-d.y));
    // Ground-hugging skirt of the column, independent of the travelling front.
    float spread=smoothstep(2.,25.,t);
    float footRadius=2.412*(98.+172.*spread+36.*smoothstep(25.,55.,t));
    // A single clock for every tier. Keep a continuous floor until the
    // brief final dissolve, even where the rolling surface is very low.
    float erosion=smoothstep(90.,98.,t);
    float footGrowth=smoothstep(2.,12.,t);
    float footOpacity=smoothstep(0.,.16,footGrowth)*(1.-smoothstep(.50,1.,erosion));
    float s=0.;
    bool refineFoot=false;
    float high=max(520.,top+35.);
    if(eye.y>high)s=(high-eye.y)/min(-.001,d.y);
    if(eye.y< -512.)s=(-512.-eye.y)/max(.001,d.y)+.01;
    vec3 source=vec3(0.,cy,0.);
    float beam=max(0.,dot(d,normalize(source-eye)));
    for(int i=0;i<460 && s<end && trans>.001;i++){
        vec3 p=eye+d*s;
        if(p.y< -512. || (p.y>high+2. && d.y>0.))break;
        float r=length(p.xz);
        float dc=1e4;
        if(!thermal && clearing && t>3. && t<43.)dc=min(dc,abs(p.y-385.)-129.);
        float db=max(-p.y,max(r-(rad*1.52+15.),p.y-top));
        // Contract the march bounds once the last wake has cleared.
        float df=max(r-mix(fringe+50.,footRadius,smoothstep(WAKE_END,WAKE_END+4.,t)),p.y-105.);
        if(thermal || erosion>=1.)df=1e4;
        float nearT=min(dc,age>0.?min(db,df):1e4);
        if(nearT>6.){s+=max(5.,nearT*.91);continue;}
        float ds=db<2. && t>0.?clamp(rad*.022,1.15,4.8):df<2. && t>0.?mix(3.2,6.,smoothstep(250.,740.,s)):8.;
        // Integrate the last, partial interval at the actual depth. Use
        // short steps around the eye, with a different phase per interval.
        // Spend fewer samples on the distant, cooled cap. Keep the near
        // field, thermal view, crest and low residual dust at full density.
        if(!thermal)ds*=1.+.30*smoothstep(19.,28.,t)*smoothstep(55.,145.,s)*smoothstep(42.,90.,p.y);
        if(refineFoot)ds=min(ds,1.65);
        refineFoot=false;
        ds=min(min(ds,.38+.092*s),end-s);
        p+=d*(ds*fract(jitter+.618034*float(i)));
        s+=ds;
        r=length(p.xz);
        float rho=0.;
        vec3 energy=vec3(0.);
        float lightD=length(p-source)/max(35.,rad);
        if(!thermal && clearing && t>3. && t<43. && dc<6.){
            float den=.0055*(shelf(p,r,0.)+shelf(p,r,1.));
            energy+=den*(vec3(.24,.32,.46)+warm*heat*1.55*exp(-.003*r));
            rho+=den;
        }
        if(t>0. && fade>0. && p.y>=0. && db<6.){
            float g,h,unused,vv;
            float sdf=shape(p,g,h);
            if(sdf<4.){
                float den=(1.-smoothstep(-7.,3.,sdf))*.107*fade;
                float delta=min(8.,thick*.165);
                float ed=shape(p+key*delta,unused,vv);
                float folds=fb((p-source)*.076+vec3(0.,-.24*t,0.));
                float sun=sat(.39+.71*(ed-sdf)/delta+.26*folds);
                float ao=sat(.5+shape(p+key*32.,unused,vv)*.018);
                vec3 ash=ashLight(sun,ao,h);
                vec3 lit=vec3(0.);
                lit+=warm*heat*(.23+.74*sun)*exp(-abs(h)*.8)*(1.-.88*smoothstep(6.,15.,t));
                float bounce=smoothstep(4.,12.,t)*(1.-smoothstep(22.,44.,t));
                lit+=bounce*vec3(.37,.098,.021)*exp(-sq((h+1.)/.74)-sq(r/(rad*.8)));
                vec3 emission=vec3(1.,.19,.022)*g*g*3.8+vec3(1.,.69,.32)*pow(g,7.)*8.;
                // Daylight exposure compensation belongs to radiant heat only.
                lit=ash*(thermal?1.+2.5*hdrDay:1.)+lit*(1.+2.5*hdrDay);
                lit+=emission*(1.+hdrDay*mix(5.,11.,smoothstep(.42,.89,g)))
                    *(1.+2.2*(1.-smoothstep(1.,10.,t)));
                // White incandescence follows the visible, occluded flame surface.
                float ignition=smoothstep(0.,.045,t)*(1.-smoothstep(.24,2.2,t));
                float hot=smoothstep(.1,.82,g+.32*folds);
                lit+=mix(vec3(1.,.42,.085),vec3(1.,.93,.72),hot)
                    *(1.6+hot*7.)*ignition*(1.+hdrDay*4.);
                lit+=vec3(1.,.63,.28)*flash*3.*(1.+hdrDay*3.);
                if(plumeMix<1.){
                    // Pure emission before the handoff. No ash or scattered light.
                    vec3 q=(p-source)/fireRadius;
                    float limb=length(q-d*dot(q,d));
                    float fire=smoothstep(.05,1.,1.18-limb+.86*(g-.38));
                    vec3 incandescent=mix(vec3(1.,.16,.009),vec3(1.,.95,.75),fire)
                        *(.46+19.*fire*fire*(1.+.17*sin(26.*t)))*(1.+4.*hdrDay);
                    den=mix(.39*(1.-smoothstep(-3.,1.8,sdf)),den,plumeMix);
                    lit=mix(incandescent,lit,plumeMix);
                }
                if(thermal){
                    den*=smoothstep(.04,.34,g);
                    lit=vec3(.78+.22*g);
                }
                rho+=den;energy+=den*lit;
            }
        }
        // Both volumes measure their full vertical profile from the local
        // surface. A shallow overlap hides mip and depth quantisation.
        vec4 floorData=vec4(0.);
        if(!thermal && plumeMix>0. && df<5. && p.y<101. &&
           ((t<WAKE_END && r<1000.) || (footOpacity>0. && r<footRadius)))
            floorData=textureLod(titanTerrain,vec2(atan(p.z,p.x+1e-6)/6.2831853+.5/256.,(r/8.+.5)/128.),0.);
        float aboveFloor=p.y-floorData.r;
        float contact=floorData.g*smoothstep(-5.,0.,aboveFloor);
        if(contact>0. && t<WAKE_END && r<1000. && aboveFloor<96.){
            float travel=r;
            float originalHeight=max(0.,60.-.005*min(travel,400.)-(58./600.)*max(0.,travel-400.));
            // Keep the footprint unchanged. 90 * 1.06 stays inside the 96-block bound.
            float height=originalHeight*(1.5-.5*smoothstep(750.,1000.,travel));
            float arrival=waveArrival(travel);
            // Start at local passage. Even the last wake clears before the
            // march bounds contract after travel plus the maximum wake lifetime.
            float sinceFront=t-arrival;
            float outward=smoothstep(0.,1000.,travel);
            float life=mix(6.,9.4,outward)/1.30;
            float settled=max(0.,sinceFront-1.);
            float blanket=.5*height*mix(.18,1.,exp2(-settled/(3.*mix(1.9,6.,outward))));
            float dustTop=t<TRAVEL_TIME?1.06*height:1.35*blanket;
            if(sinceFront>=0. && sinceFront<life*WAKE_MAX && aboveFloor<dustTop){
                // Follow a rolling crest in local radial coordinates. The front
                // overtakes a slower veil of material spread along its wake.
                vec2 dir=p.xz/max(r,.01);
                float groundY=max(aboveFloor,0.);
                float scallop=noise(vec3(dir*8.,.061*t))+.43*noise(vec3(dir*19.,2.+.085*t));
                float local=fb(vec3(dir*13.,t*.054));
                float depth=fringe-r;
                float width=max(.01,originalHeight*.83);
                float along=depth/width;
                float above=groundY/max(.01,height);
                vec2 xy=vec2(1.-along,above*2.-.91);
                // Backtrace counter-clockwise flow: the leading face curls up
                // and the top folds towards the centre. No sideways wind term.
                float b=0.,crest=0.,ridge=0.;
                if(along<2.65 && fringe<1000.){
                    // Turn the top surface back into the wake. Differential
                    // rotation keeps the highlights moving across the crest.
                    float theta=-(1.08*t+.009*fringe+1.35*scallop+.68*local)
                        -.76*exp(-1.65*dot(xy,xy));
                    vec2 foot=turn(theta)*xy;
                    vec3 trail=vec3(dir*(420.+foot.x*34.),foot.y*34.);
                    b=fb(trail*.04)+.36*fb(trail*.095);
                    float fold=sin(5.2*foot.x+2.4*foot.y+4.2*b+2.2*local);
                    ridge=.64*b+.22*fold;
                    float front=1.-length(xy)+(.37*b+.095*fold)*smoothstep(.1,.8,along);
                    float toe=1.-length(vec2((along-.64)*1.14,above*3.65))+.20*b*smoothstep(.1,.8,along);
                    crest=smoothstep(-.13,.29,max(front,toe))*(1.-smoothstep(.92,1.06,above));
                }
                // A low blanket just behind the crest, drawn continuously to the foot.
                // At the range limit the crest collapses into the settling wake.
                float collapse=smoothstep(970.,1000.,fringe);
                crest*=smoothstep(0.,.13,along)*(1.-collapse);
                float back=mix(smoothstep(0.,1.6,along),1.,collapse);
                float center=1.-smoothstep(0.,170.,r);
                float level=groundY/max(.01,blanket);
                float loss=sinceFront/life;
                // Anchor the fracture network to the ground. Large eddies bend
                // the smaller cuts instead of making one large hole per eddy.
                vec2 warp=vec2(noise(vec3(p.xz*.016,4.7)),noise(vec3(p.zx*.021,19.3)));
                vec2 uvDust=p.xz+warp*15.;
                float clump=noise(vec3(uvDust*.042,7.5));
                vec2 filaments=uvDust+dir*(5.5*clump);
                float seam=noise(vec3(filaments*.083,12.5));
                float grain=noise(vec3(filaments*.164,22.5));
                float cuts=(1.-smoothstep(.02,.17,abs(seam+.31*grain)))
                    *smoothstep(-.14,.25,grain-.57*clump+.31*warp.y);
                float pocket=.35*warp.x+.59*clump+.39*seam+.26*grain;
                // Thin fissures break through first. Ridges in between stay
                // opaque at their roots while their tops break into smaller curls.
                float expiry=clamp(1.045+pocket-.35*cuts,.295,WAKE_MAX);
                float capLoss=level*(.26+.16*cuts-.26*clump);
                float solid=1.-smoothstep(expiry-.16,expiry,loss+capLoss);
                vec3 ed=vec3(uvDust*.043,groundY*.052-.14*sinceFront);
                float residue=fb(ed)+.34*clump+.24*grain;
                float veil=back*solid*(1.-smoothstep(.78,1.04,level-.29*residue));
                float den=(.155*crest+.176*veil)*plumeMix;
                den*=contact*(1.-smoothstep(990.,1000.,travel));
                if(s<5.)localDust+=trans*ds*den;
                if(chip>=s-ds && chip<s && chip>0.){
                    // Only the travelling dust counts, never clear air or the long-lived foot.
                    occlusion=gust*smoothstep(.018,.095,den)*trans
                        *smoothstep(1.,2.4,chip)*(1.-smoothstep(8.,13.,chip));
                }
                float shade=mix(.07+above*.53+ridge+.20*xy.x+.23*local,
                                .18+.48*level+.62*residue+.25*clump-.11*cuts,back*(1.-crest));
                vec3 lit=mix(vec3(.036,.032,.038),vec3(.31,.29,.28),sat(shade));
                lit*=(.64+day+.25*dot(dir,key.xz))*(1.+2.*hdrDay);
                lit+=warm*(heat*.68*exp(-lightD)+center*.19*smoothstep(3.,11.,t)*(1.-smoothstep(18.,36.,t)));
                rho+=den;energy+=lit*den;
            }
        }
        if(contact>0. && footOpacity>0. && r<footRadius && aboveFloor<101.){
            vec2 dir=p.xz/max(.01,r);
            float edge=.87+.19*noise(vec3(dir*4.,flowTime*.033))+.07*noise(vec3(dir*11.,flowTime*.05));
            float u=(r+floorData.a)/(footRadius*edge);
            float profile=footGrowth;
            if(profile>0. && aboveFloor<98.*profile+4. && u<1.){
                // Three overlapping fronts. Their outer faces curl back over
                // the top, staggered by azimuth so they never form full rings.
                float y=max(0.,aboveFloor);
                float sector=noise(vec3(dir*6.,.031*flowTime+9.));
                float v=u+.085*sector+.028*noise(vec3(dir*18.,.08*flowTime));
                float mid=smoothstep(.45,.54,v);
                float low=smoothstep(.73,.81,v);
                // Keep a common expansion coordinate for the whole ground cloud.
                // Use the unperturbed local height so detail never drives its own speed.
                float radius=mix(r,r*(500./footRadius),.96);
                float base=profile*(71.-24.*mid-23.*low);
                float lip=min(abs(v-.49),min(abs(v-.77),abs(v-.95)));
                float ridge=profile*exp(-sq(lip/.053));
                // Broad, staggered crowns. Give adjoining heads different
                // heights and arrival times without moving the tier boundaries.
                vec2 along=dir*radius;
                float cluster=noise(vec3(along*.036,.085*flowTime+5.));
                float crown=smoothstep(-.26,.37,cluster+.36*sector);
                float arch=profile*(crown-.46)*12.;
                float h=y/max(8.,base+10.*ridge+.65*arch);
                float basal=1.-smoothstep(.12,.36,h);
                float upper=smoothstep(.58,.92,h);
                float body=1.-basal-upper;
                float phase=.24*flowTime+sector*4.+.012*radius+2.4*cluster;

                // Packed basal dust runs ahead in shallow sheets. Its vertical
                // coordinate stays attached to the terrain even as the head rises.
                // Scale the fine texture wavelengths after advection, leaving
                // the velocity field, broad heads and lighting offsets intact.
                const float detailScale=1.30;
                vec3 bed=vec3(dir*(radius-2.4*flowTime),y*2.2)/detailScale;
                float streak=basal>0.?noise(bed*vec3(.064,.064,.105)+11.):0.;
                // Convex heads rise through the middle, pushing out the front
                // and casting a broad shadow in the hollows between neighbours.
                // Close to the stem the upper flow turns inward and climbs.
                float drawIn=(1.-smoothstep(.08,.34,u))*upper;
                float lift=y-1.35*flowTime;
                vec3 mass=vec3(along,lift);
                float entrained=0.;
                if(drawIn>0.){
                    vec3 plume=vec3(dir*(radius+1.15*flowTime),y-3.35*flowTime);
                    entrained=drawIn*noise(plume*.041);
                }
                float head=noise(mass*.020+7.);
                float swell=noise(mass*.039+1.7+.38*head);
                float billow=head+.48*swell+.58*entrained;
                float bulge=body*(.26+.76*crown+.72*billow);
                // Backtrace the crest over the rising face. A bounded offset
                // gives the top a return stroke without ever winding up the base.
                float turn=phase+3.1*head+.072*y;
                float radial=radius+.07*y-2.4*bulge
                    +upper*(3.7*sin(turn)+4.*(h-.68))+5.*drawIn;
                float vertical=lift-2.6*body*swell+upper*3.8*cos(turn);
                vec3 q=vec3(dir*radial,vertical);
                float a=.156*radial+sector*4.+2.*billow;
                float b=.156*vertical+2.*billow;
                float fold=.72*body+2.65*upper;
                vec3 parcel=q+fold*vec3(dir*sin(a)*cos(b),-cos(a)*sin(b));
                // Break up axis-aligned interpolation in the fine octaves.
                // Rotate just the lobe lookup. Keep its frequency and the skin grain.
                const mat3 lobeBasis=mat3(2.,2.,-1., 1.,-2.,-2., -2.,1.,-2.)/3.;
                // Deflect the flanks across the flow, following the same
                // parcels as the main updraft. Leave the packed toe alone.
                vec2 tangent=vec2(-dir.y,dir.x);
                float flank=noise(vec3(along*.064,lift*.114)+16.);
                vec3 detail=parcel;
                // The expanding radius already scales both horizontal axes.
                // Shorten early vertical strands about a fixed mid-face height,
                // easing out as the horizontal spacing catches up.
                float stretch=.29*(1.-smoothstep(385.,610.,footRadius));
                detail.z+=stretch*(y-14.);
                detail.xy+=tangent*((1.-basal)*(6.8*flank+2.2*swell));
                detail/=detailScale;
                float rollNoise=noise(detail*.108+.48*billow);
                float lobe=noise((lobeBasis*detail)*.165+.55*rollNoise+7.);
                float fine=mix(rollNoise+.41*lobe,streak,basal*.84);

                // Keep the core solid. Only exposed crests break into wisps.
                float curl=sin(turn+1.4);
                float crest=base*(1.+.45*billow+.071*upper*fine+.065*upper*curl)+arch+7.*profile*drawIn;
                crest+=ridge*(7.5+6.*billow+5.*crown);
                // Ease tall peaks into the existing ray-march bound.
                float excess=max(0.,crest-81.*profile);
                crest=max(10.*profile,crest-excess*excess/(16.*profile+excess));
                float toe=u+.022*sector-.009*billow-.010*cluster;
                float front=(toe-.945)*footRadius+max(0.,y-.51*base)*.72
                    -profile*(basal*(5.8+4.4*streak)+9.3*bulge
                              +upper*(3.6*curl+3.1*billow+1.1*fine));
                // Erode in fractions of the local height, never outwards
                // from the centre. Modulate only the exposed surface.
                float mottling=erosion>0.?noise(p*.018+5.)+.48*noise(p*.048):0.;
                float cut=erosion*(.68+.26*billow+.12*fine+.31*mottling);
                float envelope=mix(crest,max(crest,12.*profile),erosion);
                float shell=max(y-envelope*(1.-cut),front);
                if(shell<4.5){
                    // The first visible skin gets a shorter next interval. Spend
                    // fine taps only on exposed material, not the solid interior.
                    float skin=smoothstep(-13.,-1.,shell)*(1.-smoothstep(510.,900.,s));
                    refineFoot=skin>.32 && trans>.55 && shell<3.;
                    float grit=0., reliefFine=0.;
                    if(skin>0.){
                        vec3 small=detail*.31+.66*fine;
                        grit=noise(small);
                        float edgeSun=noise(small+key.xzy*.72);
                        reliefFine=(grit-edgeSun)*skin;
                    }
                    float fray=upper*skin*(1.-erosion);
                    float fill=1.-smoothstep(-3.8,3.2,shell-2.55*skin*grit-3.4*fray*fine);

                    // Shorter tiers would otherwise turn transparent well before
                    // the centre. Equalise their vertical optical depth at release.
                    float compensation=mix(1.,71./(71.-24.*mid-23.*low),erosion);
                    float density=(.082+(.034*basal+.067*skin*smoothstep(.06,.50,fill))*(1.-erosion))
                        *fill*footOpacity*(1.-smoothstep(.64,1.25,erosion+.48*mottling))*compensation*contact;
                    float sunward=noise(mass*.020+7.+key.xzy*.24);
                    float fineSun=noise(detail*.108+.48*billow+key.xzy*.53);
                    float light=sat(.34+1.52*(head-sunward)+.53*swell+1.38*(rollNoise-fineSun)
                            +.74*lobe+1.24*reliefFine+.33*dot(dir,key.xz)*smoothstep(.52,.95,u));
                    float ao=sat(.10+.58*y/max(12.,crest)+.65*billow);
                    // Grazing light on the local curling face. Cap-relative height
                    // used to put the entire foot in permanent shadow.
                    float rim=smoothstep(.36,1.,y/max(8.,crest));
                    float relief=sat(.106+.62*light+.20*ao+.16*rim+.075*upper*curl
                        +.26*fine+.18*billow+.34*reliefFine
                        +(.16*(crown-.5)+.13*flank)*(1.-basal));
                    relief=mix(relief,.28+.56*streak+.14*reliefFine,basal*.82);
                    vec3 dust=mix(vec3(.022,.020,.021),vec3(.34,.315,.29),
                        relief*relief)*(.78+.77*hdrDay+.30*day);
                    dust+=warm*heat*(.045+.14*relief)*exp(-lightD)*(1.+2.5*hdrDay);
                    if(s<5.)localDust+=trans*ds*density;
                    rho+=density;
                    energy+=dust*density;
                }
            }
        }
        if(rho>0.){
            float alpha=1.-exp(-ds*rho);
            acc+=energy*(trans*alpha/rho);
            nearby+=trans*alpha*(1.-smoothstep(2.,20.,s));
            trans*=1.-alpha;
        }
    }
    float opacity=1.-trans;
    if(thermal)return vec4(acc,opacity);
    vec3 tint=mix(vec3(.063,.068,.113),vec3(.66,.81,1.),day);
    vec3 result=mix(tint*.29*opacity,acc,exp(-length(eye-source)*.00046));
    result+=warm*(heat*.23*pow(beam,19.)+flash*3.8*pow(beam,7.))*smoothstep(10.,length(eye-source)+11.,farT);
    if(plumeMix<1. && t>0. && beam>0.){
        float halo=length(cross(source-eye,d))/fireRadius;
        result+=vec3(1.,.49,.12)*(1.-plumeMix)*exp(-2.9*halo*halo)
            *(2.+8.*hdrDay)*smoothstep(-fireRadius,0.,farT-dot(source-eye,d));
    }
    // Premultiplied in-world effects, before GUI. Near extinction drives
    // the veil so walls and gaps in the volume also interrupt it.
    float impulse=smoothstep(0.,.04,u)*(1.-smoothstep(.04,.46,u))
        *(1.-smoothstep(760.,1000.,eyeTravel))*(1.-smoothstep(38.,148.,abs(eye.y-eyeFloor.r)))*eyeFloor.g;
    float edge=smoothstep(.10,.69,length(uv-.5));
    float immersion=smoothstep(.14,.82,nearby);
    float veil=screenStrength*(immersion*(.20+.34*edge)+impulse*(.08+.16*edge));
    result+=vec3(1.,.93,.79)*day*.11;
    result+=screenStrength*vec3(1.,.86,.63)*flash*(1.-smoothstep(500.,1100.,length(eye)))*smoothstep(3.,60.,farT)
            *(.20+.72*pow(beam,4.));
    float cover=.91*occlusion*smoothstep(.06,.35,nearby);
    result=mix(result,vec3(.029,.021,.016)*(1.+hdrDay),cover);
    opacity+=(1.-opacity)*cover;
    // Only the nearby wake and basal dust feed the lingering motes.
    if(localDust>.012 && u>.12 && farT>.62){
        float fleck=sweptChip(d,min(5.,farT),t,range,true,eyeFloor.r);
        float weight=.72*abs(fleck)*smoothstep(.012,.24,localDust)*smoothstep(.12,.65,u);
        vec3 grain=fleck>0.?vec3(.64,.52,.39):vec3(.012,.009,.007);
        result=mix(result,grain*(1.+hdrDay),weight);
        opacity+=(1.-opacity)*weight;
    }
    vec3 haze=mix(vec3(.29,.23,.16),vec3(.068,.061,.058),immersion)*(1.+1.5*hdrDay);
    return vec4(mix(result,haze,veil),opacity+(1.-opacity)*veil);
}
void main(){
    event();
    float z=texelFetch(scene,min(ivec2(uv*vec2(textureSize(scene,0))+1.e-3),textureSize(scene,0)-1),0).r;
    vec4 hit=inverseVP*vec4(uv*2.-1.,z*2.-1.,1.);
    vec3 d=normalize(hit.xyz);
    float farT=z>=1.?3500.:length(hit.xyz)/max(abs(hit.w),1e-9);
    color=integrate(d,farT);
}
