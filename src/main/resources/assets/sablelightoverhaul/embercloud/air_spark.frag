#version 150
in vec2 coord;
in float lum;
out vec4 color;
uniform bool thermal;
void main(){
    float f=coord.x*(1.-abs(coord.y));
    color=vec4(vec3(3.8,.83,.02)*lum*f+vec3(1.,1.08,.22)*lum*(f*f)*(f*f),0.);
    if(thermal)color.rgb=vec3(color.r);
}
