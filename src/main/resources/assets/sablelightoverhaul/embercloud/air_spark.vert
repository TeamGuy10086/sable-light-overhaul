#version 150
in vec3 tail,head;
in float width,energy;
uniform mat4 vp;
uniform vec3 rightDir,upDir;
out vec2 coord;
out float lum;
void main(){
    float x=(gl_VertexID==0||gl_VertexID==3||gl_VertexID==5)?0.:1.;
    float y=(gl_VertexID==0||gl_VertexID==1||gl_VertexID==3)?-1.:1.;
    vec2 side=normalize(vec2(dot(tail-head,upDir),dot(head-tail,rightDir))+.000001);
    gl_Position=vp*vec4(mix(tail,head,x)+(rightDir*side.x+upDir*side.y)*width*y,1.);
    coord=vec2(x,y);
    lum=energy;
}
