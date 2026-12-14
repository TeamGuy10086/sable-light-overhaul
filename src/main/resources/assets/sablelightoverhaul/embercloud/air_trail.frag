#version 150
in vec3 sphere;
flat in vec3 ambient;
in vec4 data;
out vec4 color;
uniform bool thermal;
uniform vec4 viewport;
uniform mat4 inverseVP;
uniform sampler2D scene,surface;
uniform int side;
uniform sampler3D field;
uniform float clock, tailAlpha;
float n(vec3 p){return textureLod(field,p/64.,0.).r-.5;}
void main(){
    vec2 uv=(gl_FragCoord.xy-viewport.xy)/viewport.zw;
    vec4 hit=inverseVP*vec4(2.*uv-1.,texture(scene,uv).r*2.-1.,1.);
    vec3 end=hit.xyz/hit.w,rd=normalize(end),off=-sphere;
    float a=dot(off,rd),d=data.x*data.x-dot(off+rd*(-a),off+rd*(-a));
    if(d<=0.)discard;
    float lo=-a-sqrt(d),hi=min(length(end),-a+sqrt(d));
    if(side!=0){
        float front=texelFetch(surface,ivec2(gl_FragCoord.xy),0).r;
        if(side<0)lo=max(lo,front);
        else hi=min(hi,front);
    }
    if(hi<=lo)discard;
    bool dust=data.z<0.;
    float theta=dust?-data.z-10.:0.;
    mat2 spin=mat2(cos(theta),sin(theta),-sin(theta),cos(theta));
    vec4 sum=vec4(0.);
    float stepT=(hi-lo)/9.;
    for(int i=0;i<9;i++){
        vec3 p=off+rd*(lo+(float(i)+.5)*stepT);
        vec3 q=p*3.3+vec3(0.,-clock*1.8,data.w);
        float z=n(q)+.52*n(q*2.1)+.27*n(q*4.21);
        if(dust){
            q=3.4*p/data.x;
            q.xy=spin*q.xy;
            q+=vec3(data.w,-clock*.84,data.w*.37);
            vec3 warp=q*.54;
            q+=vec3(n(warp),n(warp+14.),n(warp-11.))*.95;
            z=2.15*(n(q)*.54+n(q*2.13)*.27+n(q*4.31)*.14+n(q*8.67)*.075+n(q*17.4)*.04);
        }
        float r=length(p)/data.x;
        float dens=smoothstep(.0,.53,.79-r+.49*z);
        float light=clamp(.47+dot(normalize(vec3(-.68,.8,.21)),p)/data.x*.66-.32*z,0.,1.);
        vec3 ash=mix(vec3(.066,.066,.082),vec3(.64,.625,.60),light);
        float glow=max(0.,data.z)*max(.0,1.25-r+z);
        vec3 rgb=ash*ambient+vec3(2.7,.83,.08)*glow+vec3(1.,1.,.6)*smoothstep(.85,1.35,glow);
        if(thermal){
            dens*=smoothstep(.04,.45,glow);
            rgb=vec3(.95);
        }
        float A=1.-exp(-dens*stepT*data.y*(dust?1.:tailAlpha)/data.x);
        sum+=(1.-sum.a)*vec4(rgb*A,A);
    }
    color=sum;
}
