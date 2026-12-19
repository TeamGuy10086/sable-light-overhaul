"""Add Titan's optional weather opening to a separate copy of Photon + SLO."""
import re, sys, zipfile
from pathlib import Path
def daylight(data):
    text=data.decode("utf8")
    anchor="lighting += skylight * get_skylight_falloff(light_levels.y);"
    if text.count(anchor)!=1 or 'sloTitanOpening.y' in text:
        raise ValueError("unexpected Photon skylight")
    header="""#ifndef SLO_TITAN_OPENING
#define SLO_TITAN_OPENING
uniform vec4 sloTitanOpening;
#endif
"""
    return (header+text.replace(anchor,"skylight += vec3(12.0, 11.1, 9.6) * sloTitanOpening.y * ao;\n    "+anchor)).encode("utf8")

def patch(src,dst):
    changes={}
    with zipfile.ZipFile(src) as z:
        for layer in ('cumulus','altocumulus','cumulus_congestus'):
            key=f'shaders/include/sky/clouds/{layer}.glsl'
            s=z.read(key).decode('utf8')
            anchor=f'float density = clouds_{layer}_density(ray_pos);'
            if s.count(anchor)!=1 or 'sloTitanOpening' in s or 'slo_cloud_light(' not in s:
                raise ValueError(key)
            helper="""
#ifndef SLO_TITAN_OPENING
#define SLO_TITAN_OPENING
uniform vec4 sloTitanOpening;
#endif
"""
            s=helper+s.replace(anchor,anchor+"""
        if (sloTitanOpening.w>0. && density>0.) {
            vec2 offsetT=(ray_pos.xz-air_viewer_pos.xz)/CLOUDS_SCALE-sloTitanOpening.xz;
            float radiusT=sloTitanOpening.w;
            float edgeT=length(offsetT)+min(radiusT*.08,26.)*sin(.031*offsetT.x)*cos(.023*offsetT.y);
            density*=smoothstep(.77*radiusT, radiusT+min(50.,radiusT*.28),edgeT);
        }""")
            changes[key]=s.encode('utf8')
        key='shaders/include/lighting/diffuse_lighting.glsl'
        changes[key]=daylight(z.read(key))
        with zipfile.ZipFile(dst,'x') as out:
            for info in z.infolist():
                out.writestr(info,changes.get(info.filename,z.read(info)))
if __name__=='__main__':
    patch(Path(sys.argv[1]),Path(sys.argv[2]))
