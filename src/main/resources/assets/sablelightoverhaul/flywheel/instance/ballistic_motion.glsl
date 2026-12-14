// Match the existing discrete gravity step and linear interpolation between ticks.
float slo_ballistic_time(FlwInstance i){return i.timing.w<0.0 ? (flw_renderTicks-i.timing.x)*.05-i.timing.y : max(0.0,flw_renderTicks-i.timing.x-1.0);}
vec3 slo_ballistic_position(FlwInstance i,float t){
    if(i.timing.w<0.0){
        float age=max(t,0.0);
        float travel=(1.0-exp(-age*i.motion.w))/i.motion.w;
        return i.originLife.xyz+i.motion.xyz*travel-vec3(0,9.0*(age-travel)/i.motion.w,0);
    }
    float n=floor(t),f=fract(t);
    return i.originLife.xyz+i.motion.xyz*t-vec3(0,i.motion.w*(n*(n+1.0)*.5+(n+1.0)*f),0);
}
