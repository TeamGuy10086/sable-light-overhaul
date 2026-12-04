#include "sablelightoverhaul:instance/ballistic_motion.glsl"
void flw_transformBoundingSphere(in FlwInstance i,inout vec3 center,inout float radius){
    float size=i.timing.z;
    vec3 velocity=i.motion.xyz-vec3(0,i.motion.w*(floor(slo_ballistic_time(i))+1.0),0);
    float line=(min(length(velocity),1.0)*1.6+size*.5)*i.style.y;
    radius=radius*max(size,1.0)+length(center)*size+size*2.2+max(3.5,line);
    center=slo_ballistic_position(i,slo_ballistic_time(i));
}
