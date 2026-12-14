#version 150
out vec4 color;
uniform sampler2D layer;
uniform vec4 rect;
uniform float quality;
void main(){
    // Symmetric vertical taps soften row-to-row depth aliasing while preserving
    // the horizontal footprint. Clamp both taps to the current active rectangle.
    vec2 corner=gl_FragCoord.xy-.5;
    float reach=mix(.67,.64,smoothstep(.30,.70,quality));
    vec2 delta=vec2(0.,reach);
    vec2 lo=clamp(corner-delta,vec2(.5),rect.zw-.5);
    vec2 hi=clamp(corner+delta,vec2(.5),rect.zw-.5);
    vec2 invSize=1./vec2(textureSize(layer,0));
    color=.5*(texture(layer,(rect.xy+lo)*invSize)+texture(layer,(rect.xy+hi)*invSize));
}
