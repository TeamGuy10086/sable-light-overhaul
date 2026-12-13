package dev.sablelightoverhaul.client;

import java.util.regex.Pattern;

/** Small, deterministic adapters for supported native shader sources. Not a generic pack rewriter. */
public final class ThermalShaderTransform {
    private static final Pattern MAIN=Pattern.compile("\\bvoid\\s+(main)\\s*\\(\\s*(?:void\\s*)?\\)\\s*\\{");
    private static final Pattern OUTPUT=Pattern.compile("(?m)^\\s*(?:layout\\s*\\([^;]*\\)\\s*)?out\\s+vec4\\s+(\\w+)\\s*;");
    private ThermalShaderTransform(){}
    public static String nativeFragment(String name,String source){
        if(!supportedNative(name))return source;
        String code=codeOnly(source);
        if(code.contains("sloThermalMode")||code.contains("slo_original_main"))return source;
        var out=OUTPUT.matcher(code);var main=MAIN.matcher(code);
        if(!out.find()||!main.find())return source;
        int entry=main.start(),bodyStart=main.end(),bodyEnd=bodyStart,depth=1;
        for(;bodyEnd<code.length();bodyEnd++){
            char c=code.charAt(bodyEnd);
            if(c=='{')depth++;
            else if(c=='}'&&--depth==0)break;
        }
        if(depth!=0)return source;
        // Conditional/multiple entry points need a real preprocessor. Leave them untouched.
        if(main.find())return source;
        String output=out.group(1);
        boolean hot=(name.contains("rendertype_entity")&&!name.contains("shadow"))||name.contains("rendertype_eyes")||name.contains("rendertype_lightning");
        String heat="if(sloThermalMode!=0){float t="+(hot?"(.2655+.567*sqrt(sqrt(clamp(dot("+output+".rgb,vec3(.2126,.7152,.0722)),0.,1.))))":"(sloThermalBody>.5?(.2455+.567*sqrt(sqrt(clamp(dot("+output+".rgb,vec3(.2126,.7152,.0722)),0.,1.)))):.14+.28*sqrt(clamp(dot("+output+".rgb,vec3(.2126,.7152,.0722)),0.,1.)))")+";"+output+".rgb=vec3(sloTone(t));}";
        if(name.startsWith("sodium:")&&name.contains("blocks/")&&code.contains("v_Material")) {
            String emission="float((v_Material>>4u)&15u)";
            heat="if(sloThermalMode!=0){float e="+emission+";float t=e>0.?.55+.4*e/15.:(sloThermalBody>.5?(.2455+.567*sqrt(sqrt(clamp(dot("+output+".rgb,vec3(.2126,.7152,.0722)),0.,1.)))):.14+.28*sqrt(clamp(dot("+output+".rgb,vec3(.2126,.7152,.0722)),0.,1.)));"+output+".rgb=vec3(sloTone(t));}";
        }
        if(hot&&(name.contains("eyes")||name.contains("lightning")||name.contains("emissive")))heat="if(sloThermalMode!=0)"+output+".rgb=vec3(sloTone(.94));";
        if(name.startsWith("voxy:"))heat="if(sloThermalMode!=0){float t=.14+.28*sqrt(clamp(dot("+output+".rgb,vec3(.2126,.7152,.0722)),0.,1.));"+output+".rgb=vec3(sloTone(t));}";
        // Keep the real drawing code inside main. Other optional adapters locate declarations by
        // finding the main that contains their inserted color operations (e.g. Fire Control).
        // A renamed body + wrapper breaks that contract, leaving their varyings undeclared.
        var result=new StringBuilder(source.substring(0,entry));
        result.append("\n// SLO direct thermal: preserve alpha/discard and the original main body.\nuniform int sloThermalMode;\nuniform float sloThermalGain;uniform float sloThermalBias;float sloTone(float v){return clamp(v*sloThermalGain+sloThermalBias,0.,1.); }\nuniform float sloThermalBody;\n");
        result.append(source,entry,bodyStart);
        var returns=Pattern.compile("\\breturn\\s*;").matcher(code);
        returns.region(bodyStart,bodyEnd);
        int cursor=bodyStart;
        while(returns.find()){
            result.append(source,cursor,returns.start()).append('{').append(heat)
                .append(source,returns.start(),returns.end()).append('}');
            cursor=returns.end();
        }
        result.append(source,cursor,bodyEnd).append('\n').append(heat).append('\n')
            .append(source,bodyEnd,source.length());
        return result.toString();
    }
    /** Only known world programs. UI/text/custom mod programs must never be rewritten at startup. */
    private static boolean supportedNative(String id){
        if(id==null)return false;
        int colon=id.indexOf(':');String namespace=colon<0?"minecraft":id.substring(0,colon);
        String path=colon<0?id:id.substring(colon+1);
        if(namespace.equals("voxy"))return path.equals("post/blit_texture_depth_cutout.frag");
        if(namespace.equals("sodium"))return path.startsWith("blocks/")&&path.endsWith(".fsh");
        if(!namespace.equals("minecraft")&&!namespace.equals("neoforge"))return false;
        String name=path.substring(path.lastIndexOf('/')+1).replaceFirst("\\.fsh$","");
        if(name.startsWith("rendertype_entity")||name.startsWith("rendertype_item_entity"))return true;
        return switch(name){
            case "rendertype_eyes","rendertype_lightning","rendertype_solid","rendertype_cutout",
                "rendertype_cutout_mipped","rendertype_translucent","rendertype_translucent_moving_block",
                "rendertype_tripwire","rendertype_crumbling","rendertype_water_mask","rendertype_lines",
                "clouds","rendertype_clouds","particle","position","position_color","position_tex",
                "position_tex_color","position_color_lightmap" -> true;
            default -> false;
        };
    }
    /** Same-length lexical mask: source offsets remain valid while comments/quoted directives cannot fake main. */
    private static String codeOnly(String source){
        char[] code=source.toCharArray();int state=0;char quote=0;
        for(int i=0;i<code.length;i++){
            char c=source.charAt(i),next=i+1<code.length?source.charAt(i+1):0;
            if(state==1){if(c=='\n'||c=='\r')state=0;else code[i]=' ';continue;}
            if(state==2){if(c=='*'&&next=='/'){code[i]=code[++i]=' ';state=0;}else if(c!='\n'&&c!='\r')code[i]=' ';continue;}
            if(state==3){code[i]=c=='\n'||c=='\r'?c:' ';if(c=='\\'&&i+1<code.length){code[++i]=' ';}else if(c==quote)state=0;continue;}
            if(c=='/'&&next=='/'){code[i]=code[++i]=' ';state=1;}
            else if(c=='/'&&next=='*'){code[i]=code[++i]=' ';state=2;}
            else if(c=='"'||c=='\''){quote=c;code[i]=' ';state=3;}
        }
        return new String(code);
    }
    /** Voxy's fixed-location native blit owns slots 0..8; terrain is always a cold surface here. */
    public static String voxy(String source){
        if(source.contains("layout(location=31) uniform int sloThermalMode;"))return source;
        String result=nativeFragment("voxy:post/blit_texture_depth_cutout.frag",source);
        return result.replace("uniform int sloThermalMode;","layout(location=31) uniform int sloThermalMode;")
            .replace("uniform float sloThermalBody;","")
            .replace("sloThermalBody>.5?.80:","");
    }
    public static String flywheel(String source){
        if(source.contains("sloThermalMode")||!source.contains("color = flw_fogFilter(color);"))return source;
        if(source.contains("float diffuseFactor = _flw_diffuseFactor();")&&source.contains("flw_material.useLight")){
            return "uniform int sloThermalMode;\nuniform float sloThermalGain;uniform float sloThermalBias;float sloTone(float v){return clamp(v*sloThermalGain+sloThermalBias,0.,1.); }\n"+source.replace("float diffuseFactor = _flw_diffuseFactor();","if(sloThermalMode==0){\n    float diffuseFactor = _flw_diffuseFactor();")
              .replace("color = flw_fogFilter(color);","color = flw_fogFilter(color);\n    }else{float t=flw_material.useLight?(.2655+.567*sqrt(sqrt(clamp(dot(flw_fragColor.rgb,vec3(.2126,.7152,.0722)),0.,1.)))):.94;color.rgb=vec3(sloTone(t));}");
        }
        return "uniform int sloThermalMode;\nuniform float sloThermalGain;uniform float sloThermalBias;float sloTone(float v){return clamp(v*sloThermalGain+sloThermalBias,0.,1.); }\n"+source.replace("color = flw_fogFilter(color);","color = flw_fogFilter(color);\n    if(sloThermalMode!=0){float t=.2655+.567*sqrt(sqrt(clamp(dot(color.rgb,vec3(.2126,.7152,.0722)),0.,1.)));color.rgb=vec3(sloTone(t));}");
    }
}
