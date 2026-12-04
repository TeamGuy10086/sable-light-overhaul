#version 330 core
in vec2 materialPos;flat in float materialSeed;in vec4 materialTint;
layout(location=0)out vec2 detail;
uniform sampler2D atlas,bodyTex,detailNoise;
uniform vec2 viewport;
uniform float ageSeconds;
void main(){
 // Cheap coverage rejection before atlas/noise work. Detail stays inside the existing cloud.
 if(materialTint.a<=0.0)discard;
 float body=texture(bodyTex,gl_FragCoord.xy/viewport).a;if(body<.015)discard;
 vec2 p=materialPos-vec2(0,2);if(any(greaterThanEqual(abs(p),vec2(.8))))discard;
 float id=-materialSeed-64.;vec2 tile=vec2(mod(id,8.),floor(id/8.));
 vec2 uv=(tile*132.+clamp(p/.8*.5+.5,0.,1.)*128.+2.)/vec2(textureSize(atlas,0));
 vec3 layers=clamp(texture(atlas,uv).rgb,0.,1.);
 vec3 transmission=1.-layers*clamp(materialTint.a,0.,1.);
 float coverage=1.-transmission.r*transmission.g*transmission.b;
 if(coverage<.016)discard;
 // Coordinates move/rotate with each puff; no screen-space random or wall-clock jitter.
 vec2 q=p*.55+vec2(id*.173,id*.317)+vec2(.011,-.008)*ageSeconds;
 vec2 micro=texture(detailNoise,q).rg-.5;
 float footprint=max(length(dFdx(q)),length(dFdy(q)))*256.;
 float fineWeight=1.-smoothstep(1.2,3.5,footprint);
 float n=micro.r*.65+micro.g*.35*fineWeight;
 float weight=coverage*coverage;
 detail=vec2(n*weight,weight);
}
