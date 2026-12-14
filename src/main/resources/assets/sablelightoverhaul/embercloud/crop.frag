#version 150
in vec2 uv;
out vec4 color;
uniform sampler2D layer, fullDepth;
uniform vec4 rect;
uniform bool filtered;
uniform sampler2D corners;

// The unwritten border can still hold pixels from a previous viewport.
vec4 tap(vec2 p,vec2 invSize){
    return texture(layer,clamp(p,rect.xy+.5,rect.xy+rect.zw-.5)*invSize);
}
uniform bool thermal, hdr;
void reconstruct(){
    float z=texture(fullDepth,uv).r;
    vec2 local=uv*rect.zw;
    // No neighbour can be farther than 1.0. Skip the depth footprint for sky.
    if(z<.9994){
        // Include the bilinear neighbour and half a depth texel at odd sizes.
        vec2 e=vec2(1.5,filtered?2.5:1.5)/rect.zw+.5/vec2(textureSize(fullDepth,0));
        float back=max(max(texture(fullDepth,uv+e).r,texture(fullDepth,uv-e).r),
                       max(texture(fullDepth,uv+vec2(e.x,-e.y)).r,texture(fullDepth,uv+vec2(-e.x,e.y)).r));
        if(back-z>.0006){
            vec2 cell=min(floor(local),rect.zw-1.);
            vec2 center=(cell+.5)/rect.zw;
            if(abs(texture(fullDepth,center).r-z)<=.0006){
                color=texelFetch(layer,ivec2(rect.xy+cell),0);
                return;
            }
            // A low-res ray can miss the platform but smoke can still lie in
            // front of it. Reconstruct only from rays hitting the same surface.
            vec2 base=floor(local-.5);
            vec4 sum=vec4(0.);
            float weight=0.;
            for(int i=0;i<4;i++){
                vec2 c=clamp(base+vec2(i%2,i/2),vec2(0.),rect.zw-1.);
                if(abs(texture(fullDepth,(c+.5)/rect.zw).r-z)>.0006)continue;
                vec2 w=1.-abs(local-(c+.5));
                float k=w.x*w.y;
                sum+=k*texelFetch(layer,ivec2(rect.xy+c),0);
                weight+=k;
            }
            color=sum/max(weight,1e-6);
            return;
        }
    }
    vec2 p=local+rect.xy;
    vec2 invSize=1./vec2(textureSize(layer,0));
    if(filtered){
        color=texture(corners,(local+.5)/vec2(textureSize(corners,0)));
        return;
    }
    color=.25*(tap(p+.5,invSize)+tap(p-.5,invSize)
              +tap(p+vec2(.5,-.5),invSize)+tap(p+vec2(-.5,.5),invSize));
}

void main(){
    reconstruct();
    if(thermal || color.a<.01)return;
    if(hdr){color.rgb*=.30+2.4*smoothstep(.55,1.35,color.r/max(color.a,.01));return;}
    // Local glow from the already occluded FP16 layer. Stay inside the valid
    // reconstruction rectangle and the smoke silhouette at depth edges.
    vec4 bounds=rect;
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
