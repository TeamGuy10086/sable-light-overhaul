#include "/settings/GlobalSettings.glsl"
#include "/libs/Uniform.glsl"
out vec4 sloTint;
out vec2 sloAtlas;
out vec3 sloView;
flat out int sloKind;
out vec3 sloLocal;
flat out vec4 sloParams;
out vec2 sloLightmap;
void main() {
    sloView = (gl_ModelViewMatrix * gl_Vertex).xyz;
    gl_Position = gl_ProjectionMatrix * vec4(sloView, 1.0);
    sloTint = gl_Color;
    sloAtlas = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    sloLightmap = clamp(gl_MultiTexCoord1.xy / 240.0, 0.0, 1.0);
    int raw = int(floor(gl_MultiTexCoord1.x + 0.5)) & 65535;
    int tag = raw & 15;
    bool marked = (int(floor(gl_MultiTexCoord1.y + 0.5)) & 15) == 11;
    sloKind = tag == 12 && raw > 255 ? 3 :
        (marked ? (tag == 13 ? 1 : tag == 14 ? 2 : tag == 15 ? 4 : tag == 11 ? 5 : tag == 10 ? 6 : tag == 9 ? 7 : 0) : 0);
    sloLocal = vec3(0.0);
    sloParams = vec4(0.0);
    vec2 uv = gl_MultiTexCoord0.xy;
    if (sloKind == 3) {
        float q = float((raw >> 4) - 2048);
        sloLocal = vec3(uv, sign(q) * (exp2(abs(q) / 128.0) - 1.0));
        sloParams = vec4(sloTint.r, exp2((sloTint.g - .5) * 16.0), sloTint.b,
                        float(int(gl_MultiTexCoord1.y + .5) & 65535) * 64.0 / 65535.0);
        sloTint.rgb = vec3(1.0);
    } else if (sloKind == 4) {
        float seed = floor((uv.x + 1.5) / 4.0);
        sloLocal = vec3(uv.x - seed * 4.0, uv.y, seed);
    } else if (sloKind == 5) sloLocal = vec3(uv, 0.0);
    else if (sloKind == 6 && gl_Position.w > 0.0) gl_Position.z = min(gl_Position.z, gl_Position.w * .999999);
#if SR_ENABLE
    gl_Position.xy = gl_Position.xy * renderScale + (renderScale - 1.0) * gl_Position.w;
#endif
#ifdef TAA
    gl_Position.xy += taaOffset * gl_Position.w;
#endif
}
