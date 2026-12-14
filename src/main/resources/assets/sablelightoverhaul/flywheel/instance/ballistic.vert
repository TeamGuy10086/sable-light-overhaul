#include "sablelightoverhaul:instance/ballistic_motion.glsl"
void flw_instanceVertex(in FlwInstance i){
    float t=slo_ballistic_time(i),size=i.timing.z,mode=i.timing.w;
    vec3 center=slo_ballistic_position(i,t),p=flw_vertexPos.xyz;
    vec3 normal=flw_vertexNormal;
    if(mode<0.0 && (t<0.0 || t>=i.originLife.w))size=0.0;
    float angle=i.timing.y+i.style.z*t;
    if(mode<.5){
        vec3 angles=vec3(angle,angle*.79,angle*.41);
        if(mode<0.0)angles=vec3(i.style.x)+vec3(i.style.z,i.style.y,i.style.z*.41)*t;
        vec3 c=cos(angles),s=sin(angles);
        mat3 rx=mat3(1,0,0,0,c.x,s.x,0,-s.x,c.x);
        mat3 ry=mat3(c.y,0,-s.y,0,1,0,s.y,0,c.y);
        mat3 rz=mat3(c.z,s.z,0,-s.z,c.z,0,0,0,1);
        mat3 rotation=ry*rx*rz;p=rotation*p*size;normal=rotation*normal;
    }else{
        vec3 velocity=i.motion.xyz-vec3(0,i.motion.w*(floor(t)+1.0),0);
        vec3 forward=length(velocity)>1e-6?-normalize(velocity):vec3(0,1,0);
        vec3 view=flw_cameraPos-vec3(flw_renderOrigin)-center;
        vec3 side=cross(forward,view);
        if(dot(side,side)<1e-8)side=cross(forward,flw_viewInverse[1].xyz);
        if(dot(side,side)<1e-8)side=cross(forward,flw_viewInverse[0].xyz);
        side=normalize(side);
        if(mode==1.0 || mode==4.0){
            float len=(min(length(velocity),1.0)*1.6+size*.5)*i.style.y;
            p=forward*p.x*len+side*p.y*size*.5*i.style.x;
            normal=normalize(cross(forward,side));
        }else{
            vec3 right=flw_viewInverse[0].xyz,up=flw_viewInverse[1].xyz;
            vec3 spun=right*cos(angle)+up*sin(angle);up=up*cos(angle)-right*sin(angle);right=spun;
            p=right*(p.x*2.0-1.0)*size*.5*(mode==3.0?2.2:1.0)+up*p.y*size*.5*(mode==3.0?i.style.x:1.0);
            normal=normalize(cross(right,up));
        }
    }
    flw_vertexPos=vec4(center+p,1.0);flw_vertexNormal=normal;
    flw_vertexColor*=i.color;
    if(mode<0.0){
        float hot=i.color.a>1.5 ? (.32+.6*exp(-t*2.))*max(0.,1.-t/3.4) : .24*exp(-t*5.);
        flw_vertexColor.rgb+=vec3(1.,.36,.061)*hot;
        flw_vertexColor.a=1.;
    }
    if(mode>0.5 && mode<3.5){float life=clamp((t+1.0)/i.originLife.w,0.0,1.0);flw_vertexColor.a*=1.0-life*life;}
    flw_vertexOverlay=ivec2(0);uint light=uint(i.style.w);
    if(mode<0.0 && i.color.a>1.5)flw_vertexLight.x=max(flw_vertexLight.x,clamp(1.-t/3.4,0.,1.));
    flw_vertexLight=max(vec2(light&65535u,light>>16u)/256.0,flw_vertexLight);
}
