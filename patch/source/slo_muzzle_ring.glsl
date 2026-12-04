// A finite WORLD plane annulus. Output is displacement only: never colour, glow or condensation.
vec2 slo_muzzle_ring_profile(vec3 ray, float scene_t, vec4 center_radius,
                            vec4 normal_width, vec4 style, mat3 world_to_view,
                            float pixel_angle, out float hit_t) {
    hit_t=1e20;
    if(center_radius.w<=0.001 || style.x<=0.0001) return vec2(0.0);
    float denom=dot(ray,normal_width.xyz);
    if(abs(denom)<0.015) return vec2(0.0);
    float t=dot(center_radius.xyz,normal_width.xyz)/denom;
    if(t<=0.03 || t>=scene_t) return vec2(0.0);
    vec3 radial=ray*t-center_radius.xyz;
    float pixel_width=max(0.0001,t*pixel_angle);
    float width=max(normal_width.w,pixel_width*1.5);
    float radius=center_radius.w, distance2=dot(radial,radial);
    if(distance2>pow(radius+width*2.0,2.0) || distance2<pow(max(0.0,radius-width*2.0),2.0)) return vec2(0.0);
    float distance_to_center=sqrt(max(distance2,1e-10));
    float s=(distance_to_center-radius)/width;
    float bend=s*exp(-2.0*s*s);
    float resolved=clamp(radius/(pixel_width*4.0),0.0,1.0);
    float visible=smoothstep(0.0,max(0.025,width*.25),scene_t-t);
    vec2 displacement=(world_to_view*(radial/distance_to_center)).xy*(-9.0*style.x*bend*resolved*visible);
    if(dot(displacement,displacement)>1e-8)hit_t=t;
    return displacement;
}
