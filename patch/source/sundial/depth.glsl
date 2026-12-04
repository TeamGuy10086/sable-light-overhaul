#ifndef SLO_SUNDIAL_DEPTH
#define SLO_SUNDIAL_DEPTH
uniform sampler2D colortex8;
uniform sampler2D colortex12;
uniform sampler2D colortex13;

float slo_lod_z(vec2 uv) {
#ifdef LOD
    float d = getLodDepthSolid(uv);
    if (d > 0.0 && d < 1.0) {
        float z = -screenToViewPosLod(uv, d).z;
        if (z > 0.0) return z;
    }
#endif
    return 1e20;
}
float slo_scene_distance(vec2 uv, bool translucent) {
    float d = translucent ? texture(depthtex0, uv).r : texture(depthtex1, uv).r;
    float result = d > 0.0 && d < 1.0 ? length(screenToViewPos(uv, d)) : 1e20;
#ifdef LOD
    float ld = translucent ? getLodDepthWater(uv) : getLodDepthSolid(uv);
    if (ld > 0.0 && ld < 1.0) result = min(result, length(screenToViewPosLod(uv, ld)));
#endif
    return result;
}
float slo_shadow_depth(vec2 uv) {
    float d = texture(depthtex1, uv).r;
    float z = d > 0.0 && d < 1.0 ? -screenToViewPos(uv, d).z : 1e20;
    return min(z, slo_lod_z(uv));
}
float slo_cloud_distance(vec2 uv) {
    vec2 cloud = texture(colortex12, uv).rg;
    return cloud.x > 0.0 && cloud.y > 0.95 ? cloud.x : 1e20;
}
float slo_cloud_visibility(vec2 uv, float distanceToEffect) {
    vec2 cloud = texture(colortex12, uv).rg;
    return cloud.x > 0.0 ? 1.0 - clamp(cloud.y, 0.0, 1.0) * smoothstep(cloud.x, cloud.x + 2.0, distanceToEffect) : 1.0;
}
float slo_glow_visibility(vec3 source, vec2 uv, float tolerance) {
    if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) return 0.0;
    return smoothstep(-0.05, 0.05, slo_scene_distance(uv, false) + tolerance - length(source))
         * slo_cloud_visibility(uv, length(source));
}
void slo_compose_particles(inout vec3 scene, vec2 uv) {
    vec4 smoke = texture(colortex8, uv);
    if (smoke.a < 0.0001) return;
    vec2 meta = texture(colortex13, uv).rg;
    float distanceToSmoke = exp2(meta.y / max(meta.x, 1e-5)) - 1.0;
    float visible = slo_cloud_visibility(uv, distanceToSmoke);
    // Premultiplied accumulation: apply extinction to colour AND coverage exactly once.
    scene = scene * (1.0 - smoke.a * visible) + smoke.rgb * visible;
}
#endif
