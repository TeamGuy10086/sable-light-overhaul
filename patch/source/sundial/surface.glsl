#ifndef SLO_SUNDIAL_SURFACE
#define SLO_SUNDIAL_SURFACE
#include "/lib/slo/depth.glsl"
const float blocklight_scale = 1.0;
const float emission_scale = SLO_SUNDIAL_EMISSION;
const float time_noon = 0.0;
float cube(float v) { return v*v*v; }
float clamp01(float v) { return clamp(v, 0.0, 1.0); }
#define PROGRAM_DEFERRED4
#include "/lib/slo/light.glsl"
#undef PROGRAM_DEFERRED4
vec3 slo_surface_light(vec3 p, vec3 n, vec3 gn, float ao, float sky, vec3 albedo) {
    vec3 radiance = get_slo_lighting(p, n, gn, ao, sky, albedo);
    return radiance * albedo * SLO_SUNDIAL_LIGHT + sloSundialLampEmission * sloSundialLampEmission;
}
#endif
