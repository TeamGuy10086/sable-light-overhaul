package dev.sablelightoverhaul.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** Localized, depth-tested radial glare. Shared by charging muzzles and impact points. */
final class PlasmaGlare {
    private PlasmaGlare(){}
    static void draw(VertexConsumer out,LaserTestRenderer.Material material,Vec3 center,double radius,double power){
        if(power<=0||radius<=0)return;
        Vec3 view=center.normalize();
        Vec3 side=view.cross(Math.abs(view.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=view.cross(side);
        for(int ring=0;ring<8;ring++)for(int j=0;j<32;j++){
            double a=j*Math.PI/16,b=(j+1)*Math.PI/16;
            for(int index:new int[]{0,1,2,3,3,2,1,0}){
                double r=(ring+(index>=2?1:0))/8.0,angle=index==0||index==3?a:b;
                Vec3 point=center.add(side.scale(radius*r*Math.cos(angle))).add(up.scale(radius*r*Math.sin(angle)));
                double core=Math.pow(1-r,3);
                int green=(int)(18+150*core),blue=(int)(6+130*core);
                material.vertex(out,point,0xff0000|(green<<8)|blue,(int)(125*power*core));
            }
        }
        for(int sign:new int[]{-1,1}){
            Vec3 root=center.add(side.scale(sign*radius*.06)),tip=center.add(side.scale(sign*radius*1.7));
            Vec3 width=up.scale(radius*.018);
            material.vertex(out,root.add(width),0xffc3a0,(int)(110*power));
            material.vertex(out,root.subtract(width),0xffc3a0,(int)(110*power));
            material.vertex(out,tip,0xff2008,0);
            material.vertex(out,tip,0xff2008,0);
        }
    }
}
