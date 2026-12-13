package dev.sablelightoverhaul.client;

import dev.sablelightoverhaul.SableLightOverhaul;
import dev.sablelightoverhaul.api.ClientSmoothboreMuzzleApi;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/** Local preview, no server command, sound, damage, or block writes. */
@EventBusSubscriber(modid=SableLightOverhaul.ID,value=Dist.CLIENT)
public final class SmoothboreMuzzleDebug {
    private SmoothboreMuzzleDebug(){}
    @SubscribeEvent public static void register(RegisterClientCommandsEvent event){
        if (!Boolean.getBoolean("slo.enableTestControls")) return;
        event.getDispatcher().register(Commands.literal("slosmoothbore")
            .executes(ctx->fire(1)).then(Commands.argument("diameter",DoubleArgumentType.doubleArg(.02,8))
                .executes(ctx->fire(DoubleArgumentType.getDouble(ctx,"diameter")))));
    }
    private static int fire(double diameter){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return 0;
        var axis=mc.player.getLookAngle();var at=mc.player.getEyePosition().add(axis.scale(6));
        var pose=new ClientSmoothboreMuzzleApi.Pose(at,axis);
        return ClientSmoothboreMuzzleApi.fire(mc.level,java.util.UUID.randomUUID(),mc.level.random.nextLong(),diameter,(level,partial)->pose)?1:0;
    }
}
