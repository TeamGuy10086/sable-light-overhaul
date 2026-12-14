#version 150
in vec3 center, lightRgb;
flat out vec3 ambient;
in float radius,weight,heat,phase;
uniform mat4 vp;
uniform vec3 rightDir,upDir;
out vec3 sphere;
out vec4 data;
void main(){
    vec2 p=vec2((gl_VertexID==0||gl_VertexID==3||gl_VertexID==5)?-1.:1.,
                (gl_VertexID==0||gl_VertexID==1||gl_VertexID==3)?-1.:1.);
    gl_Position=vp*vec4(center+(rightDir*p.x+upDir*p.y)*radius*1.45,1.);
    data=vec4(radius,weight,heat,phase);
    sphere=center; ambient=lightRgb;
}
