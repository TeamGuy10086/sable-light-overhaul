// Match the existing discrete gravity step and linear interpolation between ticks.
float slo_ballistic_time(FlwInstance i){return max(0.0,flw_renderTicks-i.timing.x-1.0);}
vec3 slo_ballistic_position(FlwInstance i,float t){
    float n=floor(t),f=fract(t);
    return i.originLife.xyz+i.motion.xyz*t-vec3(0,i.motion.w*(n*(n+1.0)*.5+(n+1.0)*f),0);
}
