#ifndef SLO_PLASMA_STYLE
#define SLO_PLASMA_STYLE
// w=1+distortion. A missing v3 mod leaves w=0, preserving the legacy palette.
uniform vec4 sloPlasmaColor0, sloPlasmaColor1, sloPlasmaColor2, sloPlasmaColor3;
vec4 slo_plasma_color(int slot) {
    if(slot==0) return sloPlasmaColor0;
    if(slot==1) return sloPlasmaColor1;
    if(slot==2) return sloPlasmaColor2;
    return sloPlasmaColor3;
}
vec3 slo_plasma_tint(vec3 legacy, int slot) {
    vec4 style=slo_plasma_color(slot);
    if(style.w<0.5 || style.x<0.0) return legacy;
    float value=max(legacy.r,max(legacy.g,legacy.b));
    float white=min(legacy.r,min(legacy.g,legacy.b))/max(value,1e-6);
    return value*mix(clamp(style.rgb,0.0,1.0),vec3(1.0),clamp(white,0.0,1.0));
}
vec3 slo_plasma_day_target(int slot) {
    vec4 style=slo_plasma_color(slot);
    return style.w<0.5 || style.x<0.0 ? vec3(0.16,-0.76,-0.85) : clamp(style.rgb,0.0,1.0)*1.01-0.85;
}
#endif

#ifndef SLO_PLASMA_END_GRID
#define SLO_PLASMA_END_GRID
uniform sampler2D sloPlasmaEndDepth;
uniform vec4 sloPlasmaEndSide0, sloPlasmaEndSide1, sloPlasmaEndSide2, sloPlasmaEndSide3;
vec4 slo_plasma_grid_side(int slot) {
    if (slot == 0) return sloPlasmaEndSide0;
    if (slot == 1) return sloPlasmaEndSide1;
    if (slot == 2) return sloPlasmaEndSide2;
    return sloPlasmaEndSide3;
}
float slo_plasma_end_length(vec3 pos, vec4 source, vec4 beam, int slot) {
    vec4 side = slo_plasma_grid_side(slot);
    if (!(side.w > 0.0)) return source.w;
    vec3 local = pos - (source.xyz + beam.xyz * source.w);
    vec3 up = normalize(cross(beam.xyz, side.xyz));
    vec2 grid = vec2(dot(local, side.xyz), dot(local, up)) / side.w;
    // The halo outside the bright core inherits the nearest radial edge's end depth.
    grid *= min(1.0, 4.7 / max(length(grid), 0.001));
    ivec2 cell = ivec2(clamp(floor(grid + 5.5), vec2(0.0), vec2(10.0)));
    float depth = texelFetch(sloPlasmaEndDepth, ivec2(slot * 11 + cell.x, cell.y), 0).r;
    return max(0.0, source.w - 2.2 + depth);
}
#endif

// Camera-relative origin and unit axis. Integrate a parabolic radial density between two flat caps.
uniform float sloPlasmaVolumeMix;

float slo_plasma_envelope(float axial, vec2 phase) {
    return 0.65 + 0.23 * sin(axial * 0.85 + phase.x) + 0.12 * sin(axial * 1.71 + phase.y);
}

// Two long waves advect the contour; slow phase modulation varies the spacing.
float slo_plasma_edge_scale(float axial, vec3 radial, vec2 phase) {
    float side = dot(radial, vec3(0.63, -0.74, 0.48));
    float slow = sin(phase.y + axial * 0.065 + side * 0.16);
    float longWave = sin(axial * 0.20 + phase.x + 0.65 * slow + side * 0.19);
    float shoulder = sin(axial * 0.33 + phase.x + phase.y + side * 0.27);
    return 0.86 + 0.05 * longWave + (0.0175 + 0.006 * slow) * shoulder;
}

// Limit the apparent width near the camera as well as the physical radius in world space.
// Compare a visible point with the matching point on the finite beam axis.
float slo_plasma_axis_mask(vec3 ray, vec3 axisPoint, float edgeScale) {
    float forward = dot(ray, axisPoint);
    if (!(forward > 0.0)) return 0.0;
    vec3 perpendicular = axisPoint - ray * forward;
    float slope2 = dot(perpendicular, perpendicular) / (forward * forward);
    // Expand the near-camera contour along with the physical radius.
    return 1.0 - smoothstep(0.03109, 0.07180, slope2 / (edgeScale * edgeScale));
}

vec4 slo_plasma_light(vec3 ray, vec3 surface, vec4 source, vec4 beam, vec4 phase, float volumeGain, int slot) {
    vec3 axis = beam.xyz;
    if (!(source.w > 0.0 && beam.w > 0.0 && dot(axis, axis) > 0.99)) return vec4(0.0);
    float radius = beam.w * 0.46;
    vec4 gridSide = slo_plasma_grid_side(slot);
    float maxLength = source.w + (gridSide.w > 0.0 ? 3.0 : 0.0);
    vec3 end = source.xyz + maxLength * axis;
    if (max(dot(ray, source.xyz), dot(ray, end)) <= 0.0) return vec4(0.0);
    vec3 offset = -source.xyz;
    float z = dot(offset, axis), dz = dot(ray, axis);
    vec3 p = offset - axis * z, v = ray - axis * dz;
    float vv = dot(v, v);
    // Angular masking confines near-eye light without a blind sphere around the emitter.
    float lo = 0.02, hi = min(length(surface), length(source.xyz) + maxLength + radius);
    if (abs(dz) > 1e-6) {
        vec2 caps = vec2(-radius - z, maxLength + radius - z) / dz;
        lo = max(lo, min(caps.x, caps.y));
        hi = min(hi, max(caps.x, caps.y));
    } else if (z < -radius || z > maxLength + radius) {
        hi = 0.0;
    }
    float rr = radius * radius;
    if (vv > 1e-8) {
        float nearest = -dot(p, v) / vv;
        vec3 radial = p + nearest * v;
        float chord2 = (rr - dot(radial, radial)) / vv;
        if (chord2 > 0.0) {
            float halfChord = sqrt(chord2);
            lo = max(lo, nearest - halfChord);
            hi = min(hi, nearest + halfChord);
        } else hi = lo;
    }
    float span = max(0.0, hi - lo);
    vec3 middle = p + v * (lo + 0.5 * span);
    float integrated = 0.0;
    // Reuse the collision grid, so open sectors keep their halo beyond the centre hit.
    for (int sampleIndex = 0; sampleIndex < 8; ++sampleIndex) {
        float distance = lo + (float(sampleIndex) + 0.5) * span / 8.0;
        vec3 point = ray * distance;
        float axial = z + dz * distance;
        vec3 radialPoint = p + v * distance;
        float limit = slo_plasma_end_length(point, source, beam, slot);
        float cap = smoothstep(-radius * 0.5, radius * 0.15, axial)
                  * (1.0 - smoothstep(limit - radius * 0.1, limit + radius * 0.5, axial));
        float shape = slo_plasma_edge_scale(axial, radialPoint, 18.0 * phase.zw);
        float radialFade = 1.0 - smoothstep(shape - 0.16, shape, length(radialPoint) / radius);
        integrated += span / 8.0 * max(0.0, 1.0 - dot(radialPoint, radialPoint) / rr) * cap * radialFade;
    }
    if (!(integrated > 0.0)) return vec4(0.0);
    float midDistance = lo + 0.5 * span;
    float axialMid = clamp(z + dz * midDistance, 0.0, maxLength);
    float edgeScale = slo_plasma_edge_scale(axialMid, middle, 18.0 * phase.zw);
    float edgeFade = 1.0 - smoothstep(edgeScale - 0.16, edgeScale, length(middle) / radius);
    float eyeFade = edgeFade * smoothstep(0.02, 0.35, midDistance)
                  * slo_plasma_axis_mask(ray, source.xyz + axis * axialMid, edgeScale);
    float density = volumeGain * 0.15 * min(integrated, 8.0) * eyeFade
                  * slo_plasma_envelope(z + dz * midDistance, 18.0 * phase.xy);
    density *= max(0.0, 1.0 - dot(middle, middle) / rr);
    float scatter = 1.0 - exp(-density);
    vec3 radiance = vec3(1.0, 0.017, 0.006) * (1.6 * scatter);
    // Side-on glare is additive only and confined to rays that see the beam interior.
    // Test the axis itself against scene depth; the near skin can peek around a wall.
    float axisDepth = dot(source.xyz + axis * axialMid, ray);
    float visible = smoothstep(0.0, 0.20, length(surface) - axisDepth);
    float side = smoothstep(0.20, 0.85, vv);
    float radial = length(middle) / radius;
    // Keep a faint inner shoulder, with the strongest glare outside the white core.
    float shoulder = mix(0.12, 1.0, smoothstep(0.29, 0.58, radial))
                   * (1.0 - smoothstep(0.62, 0.99, radial));
    float glare = side * visible * shoulder * eyeFade * smoothstep(0.0, 0.8, span);
    float crest = 0.95 + 0.05 * sin(axialMid * 0.08 + 144.0 * phase.z);
    radiance += vec3(2.4, 0.115, 0.023) * glare * crest;
    return vec4(slo_plasma_tint(radiance, slot), scatter);
}
