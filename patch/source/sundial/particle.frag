#include "/settings/GlobalSettings.glsl"
#include "/libs/Uniform.glsl"
#include "/libs/GbufferData.glsl"
#include "/lib/slo/depth.glsl"
#include "/lib/slo/gas.glsl"
#include "/lib/slo/smoke.glsl"
uniform vec2 sloSmokePixelScale;
#define gl_FragCoord vec4(gl_FragCoord.xy * max(sloSmokePixelScale, vec2(1.0)), gl_FragCoord.zw)
in vec4 sloTint;
in vec2 sloAtlas;
in vec3 sloView;
flat in int sloKind;
in vec3 sloLocal;
flat in vec4 sloParams;
in vec2 sloLightmap;
layout(location=0) out vec4 sloColor;
layout(location=1) out vec4 sloCoverage;
/*
const int colortex8Format = RGBA16F;
const int colortex12Format = RG16F;
const int colortex13Format = RGBA16F;
*/
const vec4 colortex8ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const vec4 colortex12ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const vec4 colortex13ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
void main() {
    vec2 uv = gl_FragCoord.xy * texelSize;
    if (-sloView.z > slo_lod_z(uv)) discard;
    float nearDepth = texture(depthtex1, uv).r;
    if (nearDepth > 0.0 && nearDepth < 1.0 && -sloView.z > -screenToViewPos(uv, nearDepth).z + 0.03) discard;
    vec4 c = sloTint;
    if (sloKind <= 2) c *= texture(gtexture, sloAtlas);
    else if (sloKind == 3) c = slo_gas_volume(sloLocal, sloParams, sloTint.a, sloView, slo_scene_distance(uv, false));
    else if (sloKind == 4) c = slo_smoke_tinted(sloLocal.xy, round(sloLocal.z), sloTint);
    else if (sloKind == 5) c = slo_ribbon_sample(sloLocal.xy) * sloTint;
    c.rgb = pow(max(c.rgb, vec3(0.0)), vec3(2.2));
    if (sloKind == 0) {
        c.rgb *= max(vec3(0.015), pow(sloLightmap.x, 3.0) * commonLightColor + vec3(sloLightmap.y * .15));
    } else if (sloKind == 1 || sloKind == 3 || sloKind == 7) c.rgb *= 3.14159 * SLO_SUNDIAL_EMISSION;
    else if (sloKind == 6) c.rgb *= SLO_SUNDIAL_TRACER_GAIN * SLO_SUNDIAL_EMISSION;
    else if (sloKind == 4 && abs(round(sloLocal.z)) >= 128.0) {
        c = slo_thermal_coverage(c);
        c.rgb += vec3(2.2, .72, .12) * sloThermalHeat * sloSmokeOptions.w * SLO_SUNDIAL_EMISSION;
    }
    if (c.a < 0.002) discard;
    sloColor = c;
    float a = clamp(c.a, 0.0, 1.0);
    sloCoverage = vec4(a, log2(1.0 + length(sloView)) * a, 0.0, a);
}
/* RENDERTARGETS: 8,13 */
