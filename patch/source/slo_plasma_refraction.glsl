// Finite near-beam heat field. Offset in pixels, sampled before foreground fog/smoke.
vec2 slo_plasma_refract(vec3 ray, float sceneT, vec4 source, vec4 beam,
                       vec4 phase, int slot, out float nearest) {
    nearest=1e20;
    vec4 style=slo_plasma_color(slot);
    float strength=max(0.0,style.w-1.0)*(1.0-sloPlasmaExtinction[slot]);
    if(strength<=0.0 || source.w<=0.0 || beam.w<=0.0) return vec2(0.0);
    vec3 axis=beam.xyz;
    float c=dot(ray,axis),a=dot(ray,source.xyz),b=dot(axis,source.xyz);
    float along=clamp((c*a-b)/max(1e-5,1.0-c*c),0.0,source.w);
    vec3 foot=source.xyz+axis*along;
    float distance=dot(ray,foot);
    if(distance<=0.05 || sceneT<distance-0.1) return vec2(0.0);
    vec3 radial=ray*distance-foot;
    float radius=beam.w*0.38,r=length(radial)/radius;
    if(r>=1.0 || along>slo_plasma_end_length(ray*distance,source,beam,slot)+0.05) return vec2(0.0);
    float mask=smoothstep(0.20,0.46,r)*(1.0-smoothstep(0.68,1.0,r));
    mask*=smoothstep(0.0,radius*0.5,along)*(1.0-smoothstep(source.w-radius,source.w,along));
    float angle=dot(radial,vec3(0.63,-0.74,0.48))/radius;
    // Axial phases are the same integrated clock as the core and volume light.
    float wave=sin(along*0.85+phase.x+angle*2.1);
    float detail=sin(along*1.71+phase.y-angle*3.3);
    vec2 outward=(mat3(gbufferModelView)*radial).xy;
    outward/=max(length(outward),1e-5);
    vec2 axial=(mat3(gbufferModelView)*axis).xy;
    axial/=max(length(axial),1e-5);
    nearest=distance;
    return strength*mask*(outward*(3.6*wave+1.2*detail)+axial*(0.8*detail));
}
