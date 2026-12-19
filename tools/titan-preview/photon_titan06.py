"""Build an isolated P0.6 archive from the installed Photon Titan P0.5 tree."""
from pathlib import Path
import re,sys,zipfile

# All cloud-layer density inputs are camera-relative, before wind/world offsets.
common = """
#ifndef SLO_TITAN_CLEAR
#define SLO_TITAN_CLEAR
#ifndef SLO_TITAN_OPENING
#define SLO_TITAN_OPENING
uniform vec4 sloTitanOpening;
#endif
float slo_titan_cloud(vec2 point, float layer) {
    if (sloTitanOpening.w <= 0.0) return 1.0;
    float opening = sloTitanOpening.w;
    float radius = max(0.0, opening * (1.0 - 0.19*layer) - 90.0*layer);
    if (radius <= 0.0) return 1.0;
    vec2 offset = point / CLOUDS_SCALE - sloTitanOpening.xz;
    float edge = length(offset) + min(radius*.08, 32.)*sin(.031*offset.x)*cos(.023*offset.y);
    return mix(1.,smoothstep(.75*radius,1.05*radius,edge),smoothstep(0.,45.,radius));
}
#endif
"""
light = """
    if (sloTitanLight.w > 0.0) {
        vec3 toward = sloTitanLight.xyz - scene_pos;
        float d2 = dot(toward,toward);
        float facing = max(0.,dot(normal,toward*inversesqrt(max(d2,.01))));
        float visible = smoothstep(.08,.82,light_levels.y)*ao;
        float fall = (1.-smoothstep(490000.,1210000.,d2))/(1.+d2/129600.);
        skylight += vec3(5.6,4.04,2.55)*sloTitanLight.w*fall*visible*(.24+.76*facing);
    }
"""

def modify(key,s):
    if key.endswith('/diffuse_lighting.glsl'):
        anchor='lighting += skylight * get_skylight_falloff(light_levels.y);'
        assert s.count(anchor)==1 and 'sloTitanOpening.y' in s and 'sloTitanLight' not in s
        return s.replace('#define INCLUDE_LIGHTING_DIFFUSE_LIGHTING','#define INCLUDE_LIGHTING_DIFFUSE_LIGHTING\nuniform vec4 sloTitanLight;',1).replace(anchor,light+'    '+anchor)
    name=Path(key).stem
    layers={'cumulus':'0.0','altocumulus':'.36','cumulus_congestus':'.15','cirrus':'.72','noctilucent':'1.0'}
    if name not in layers or '/sky/clouds/' not in key:return s
    if 'sloTitanOpening.w' in s:
        s,n=re.subn(r'        if \(sloTitanOpening\.w>0\. && density>0\.\) \{[^}]*\}', '',s)
        assert n==1
    at=s.index('float clouds_'+name+'_density(')
    start=s.index('{',at)+1
    end=s.index('\n}',start)
    body=s[start:end]
    value='coord' if 'vec2 coord' in s[at:start] else 'pos.xz'
    k=body.rindex('    return ')
    body='\n    float titanWeight = slo_titan_cloud('+value+', '+layers[name]+');\n    if (titanWeight<=0.) return 0.;'+body[:k]+body[k:].replace('    return ','    return titanWeight * (',1).replace(';',');',1)
    return s[:at]+common+s[at:start]+body+s[end:]

def build(root,dest):
    changes={}
    for file in (root/'shaders/include').rglob('*.glsl'):
        key=file.relative_to(root).as_posix()
        if '/sky/clouds/' not in key and not key.endswith('/diffuse_lighting.glsl'):continue
        orig=file.read_text(encoding='utf8')
        s=modify(key,orig)
        if s!=orig:changes[key]=s.encode()
    if len(changes)!=6:raise ValueError(changes.keys())
    with zipfile.ZipFile(dest,'x',compression=zipfile.ZIP_DEFLATED) as out:
        for file in (root/'shaders').rglob('*'):
            if file.is_file():
                key=file.relative_to(root).as_posix()
                if key in changes:out.writestr(key,changes[key])
                else:out.write(file,key)
    print(*changes,sep='\n')
if __name__=='__main__':build(Path(sys.argv[1]),Path(sys.argv[2]))
