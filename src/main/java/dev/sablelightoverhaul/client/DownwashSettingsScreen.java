package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.lighting.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Vanilla widgets: the device remains configurable without an optional UI toolkit. */
public final class DownwashSettingsScreen extends Screen {
    private static final String PREFIX="sablelightoverhaul.downwash.";
    private static final String[] FIELDS={"width","size","count","maximum","near","minimum","far"};
    private static final String[] FLAGS={"terrainColor","perParticleColor","followGround","hideModel"};
    private final DownwashSettingsPayload original;
    private final EditBox[] fields=new EditBox[7];
    private final boolean[] flags=new boolean[4];
    private final Button[] toggles=new Button[4];
    private int tilt,left,top,panelWidth,columnWidth;
    private Button angle;
    private Component error=Component.empty();
    public DownwashSettingsScreen(DownwashSettingsPayload data){super(Component.translatable(PREFIX+"settings"));original=data;tilt=data.tilt();}
    @Override protected void init(){
        panelWidth=Math.min(440,width-16);left=(width-panelWidth)/2;top=Math.max(4,(height-226)/2);columnWidth=(panelWidth-24)/2;
        for(int i=0;i<fields.length;i++){
            var box=new EditBox(font,left+12+(i%2)*columnWidth+columnWidth-66,top+30+(i/2)*26,60,18,Component.translatable(PREFIX+FIELDS[i]));
            box.setMaxLength(24);box.setFilter(s->s.chars().allMatch(c->"0123456789.eE+-".indexOf(c)>=0));
            box.setTooltip(Tooltip.create(Component.translatable(PREFIX+FIELDS[i]+".hint")));
            fields[i]=addRenderableWidget(box);
        }
        for(int i=0;i<flags.length;i++){
            final int index=i;
            toggles[i]=addRenderableWidget(Button.builder(Component.empty(),b->{flags[index]=!flags[index];updateToggle(index);})
                .bounds(left+12+(i%2)*columnWidth,top+136+(i/2)*22,columnWidth-6,20).build());
        }
        for(int i=0;i<flags.length;i++)toggles[i].setTooltip(Tooltip.create(Component.translatable(PREFIX+FLAGS[i]+".hint")));
        angle=addRenderableWidget(Button.builder(Component.empty(),b->{tilt=(tilt+20)%80;updateAngle();})
            .bounds(left+12+columnWidth,top+108,columnWidth-6,20).build());
        int x=width/2-140;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->save()).bounds(x,top+202,88,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"),b->onClose()).bounds(x+96,top+202,88,20).build());
        addRenderableWidget(Button.builder(Component.translatable(PREFIX+"reset"),b->{tilt=0;fill(DownwashSettings.DEFAULT);error=Component.empty();})
            .bounds(x+192,top+202,88,20).build());
        fill(original.settings());
    }
    private void fill(DownwashSettings value){
        var n=value.numbers();for(int i=0;i<n.length;i++)fields[i].setValue(Double.toString(n[i]));
        flags[0]=value.terrainColor();flags[1]=value.perParticleColor();flags[2]=value.followGround();flags[3]=value.hideModel();
        for(int i=0;i<flags.length;i++)updateToggle(i);updateAngle();
    }
    private void updateToggle(int i){if(i==0)toggles[1].active=flags[0];toggles[i].setMessage(Component.literal(flags[i]?"[✓] ":"[ ] ").append(Component.translatable(PREFIX+FLAGS[i])));}
    private void updateAngle(){angle.setMessage(Component.translatable(PREFIX+"tilt",tilt));}
    private void save(){
        try{
            var n=new double[7];for(int i=0;i<n.length;i++)n[i]=Double.parseDouble(fields[i].getValue());
            var value=new DownwashSettings(n[0],n[1],n[2],n[3],n[4],n[5],n[6],flags[0],flags[1],flags[2],flags[3]);
            if(minecraft.getConnection()==null||!minecraft.getConnection().hasChannel(DownwashSettingsPayload.Apply.TYPE)){error=Component.translatable(PREFIX+"noChannel");return;}
            PacketDistributor.sendToServer(new DownwashSettingsPayload.Apply(new DownwashSettingsPayload(original.anchor(),value,tilt)));onClose();
        }catch(IllegalArgumentException invalid){error=Component.translatable(PREFIX+"invalid");}
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xB0000000);g.fill(left,top,left+panelWidth,top+226,0xEE20252B);
        g.drawCenteredString(font,title,width/2,top+9,0xFFFFFF);
        for(int i=0;i<fields.length;i++){
            var label=Component.translatable(PREFIX+FIELDS[i]);
            g.drawString(font,font.plainSubstrByWidth(label.getString(),columnWidth-72),left+12+(i%2)*columnWidth,top+35+(i/2)*26,0xEEEEEE,false);
        }
        g.drawCenteredString(font,error.getString().isEmpty()?Component.translatable(PREFIX+"distanceHint"):error,width/2,top+185,error.getString().isEmpty()?0xADB9C5:0xFF7777);
        super.render(g,mx,my,partial);
    }
    // Screen.render calls renderBackground before its widgets. Our panel is already drawn above;
    // the vanilla blur here would blur its labels while leaving the widgets sharp.
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){}
    @Override public boolean isPauseScreen(){return false;}
}
