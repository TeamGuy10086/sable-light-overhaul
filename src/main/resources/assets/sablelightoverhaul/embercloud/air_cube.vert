#version 150
in vec3 center,spin,tint;
in float hot, diameter;
uniform mat4 vp;


out vec3 rgb;
out vec3 local;


mat3 turn(vec3 a){
    vec3 c=cos(a),s=sin(a);
    return mat3(c.z,s.z,0,-s.z,c.z,0,0,0,1)*mat3(c.y,0,-s.y,0,1,0,s.y,0,c.y)*mat3(1,0,0,0,c.x,s.x,0,-s.x,c.x);
}
void main(){
    int axis=gl_VertexID/12,index=gl_VertexID%6;
    float side=(gl_VertexID/6)%2==0?-1.:1.;
    float u=index==1||index==2||index==4?1.:-1.;
    float v=index==0||index==1||index==3?-1.:1.;
    vec3 pos=vec3(side,u,v)*.5,normal=vec3(side,0,0);
    if(axis==1){pos=pos.zxy;normal=normal.zxy;}
    if(axis==2){pos=pos.yzx;normal=normal.yzx;}
    mat3 R=turn(spin);
    vec3 p=center+R*(pos*diameter),N=R*normal;
    gl_Position=vp*vec4(p,1.);
    float lit=max(0.,dot(N,normalize(vec3(-.62,.85,.26))));
    rgb=tint*(.57+.55*lit+.14*N.y)+vec3(1.,.36,.061)*hot*(.55+.38*lit);
    local=pos;
}
