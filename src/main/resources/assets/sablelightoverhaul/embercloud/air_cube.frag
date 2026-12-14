#version 150
in vec3 rgb,local;
out vec4 color;
uniform bool thermal;
float hash(vec3 p){
    p=fract(p*.1031);p+=dot(p,p.yzx+33.33);return fract((p.x+p.y)*p.z);
}
void main(){
    vec3 a=abs(local);
    float rim=max(max(min(a.x,a.y),min(a.y,a.z)),min(a.x,a.z));
    float grain=hash(floor(local*12.));
    vec3 c=rgb*(.92+.16*grain)*(1.-.21*smoothstep(.45,.5,rim));
    color=vec4(thermal ? vec3(clamp(.34+c.r*.65,0.,1.)) : c,1.);
}
