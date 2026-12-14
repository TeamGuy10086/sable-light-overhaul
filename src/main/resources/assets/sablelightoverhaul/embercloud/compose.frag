#version 150
in vec2 uv;
out vec4 color;
uniform sampler2D layer;
uniform bool coarse;
uniform sampler2D fullDepth;
uniform bool thermal, hdr;
uniform sampler2D volumeDepth;
uniform mat4 inverseVP;
uniform bool hasSurface;
// A terrain silhouette behind the volume is not a discontinuity in the smoke.
// Keep the regular reconstruction kernel when all four rays hit smoke in front.
bool foreground(vec2 local,vec4 bounds,float z){
    if(!hasSurface)return false;
    vec4 hit=inverseVP*vec4(uv*2.-1.,z*2.-1.,1.);
    float distanceToScene=length(hit.xyz/hit.w);
    vec2 base=floor(local-.5);
    for(int i=0;i<4;i++){
        vec2 cell=clamp(base+vec2(i%2,i/2),vec2(0.),bounds.zw-1.);
        float d=texelFetch(volumeDepth,ivec2(bounds.xy+cell),0).r;
        if(d+.1>=distanceToScene)return false;
    }
    return true;
}
void reconstruct(){
    // Keep the reconstruction footprint small across foreground silhouettes.
    vec2 d=.5/vec2(textureSize(layer,0));
    if(coarse){
        float z=texture(fullDepth,uv).r;
        vec2 extent=2.4*d;
        float back=max(max(texture(fullDepth,uv+extent).r,texture(fullDepth,uv-extent).r),
                       max(texture(fullDepth,uv+vec2(extent.x,-extent.y)).r,texture(fullDepth,uv+vec2(-extent.x,extent.y)).r));
        vec4 rect=vec4(0.,0.,vec2(textureSize(layer,0)));
        vec2 local=uv*rect.zw;
        if(back-z>.0006 && !foreground(local,rect,z)){
            // Renormalize every matching ray. Never switch to a single nearest
            // texel at the outline: that exposes the 2x2 march jitter pattern.
            vec2 base=floor(local-.5);
            vec4 sum=vec4(0.);
            float weight=0.;
            for(int i=0;i<4;i++){
                vec2 c=clamp(base+vec2(i%2,i/2),vec2(0.),rect.zw-1.);
                if(abs(texture(fullDepth,(c+.5)/rect.zw).r-z)>.0006){
                    if(!hasSurface)continue;
                    vec4 hit=inverseVP*vec4(uv*2.-1.,z*2.-1.,1.);
                    if(texelFetch(volumeDepth,ivec2(rect.xy+c),0).r+.1>=length(hit.xyz/hit.w))continue;
                }
                vec2 w=1.-abs(local-(c+.5));
                float k=w.x*w.y;
                sum+=k*texelFetch(layer,ivec2(rect.xy+c),0);
                weight+=k;
            }
            color=sum/max(weight,1e-6);
            return;
        }
    }
    color=.25*(texture(layer,uv+d)+texture(layer,uv-d)
              +texture(layer,uv+vec2(d.x,-d.y))+texture(layer,uv+vec2(-d.x,d.y)));
}


void main(){
    reconstruct();
    if(thermal || color.a<.01)return;
    if(hdr){color.rgb*=.30+2.4*smoothstep(.55,1.35,color.r/max(color.a,.01));return;}
    // Local glow from the already occluded FP16 layer. Stay inside the valid
    // reconstruction rectangle and the smoke silhouette at depth edges.
    vec4 bounds=vec4(0.,0.,vec2(textureSize(layer,0)));
    vec2 size=vec2(textureSize(layer,0));
    vec2 center=bounds.xy+uv*bounds.zw;
    vec3 glow=vec3(0.);
    for(int i=0;i<4;i++){
        vec2 offset=vec2((i%2)*2-1,(i/2)*2-1)*1.75;
        vec2 point=clamp(center+offset,bounds.xy+.5,bounds.xy+bounds.zw-.5);
        glow+=max(texture(layer,point/size).rgb-vec3(1.),vec3(0.));
    }
    color.rgb+=.085*color.a*glow;
}
