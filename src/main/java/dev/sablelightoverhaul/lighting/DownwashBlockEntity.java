package dev.sablelightoverhaul.lighting;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class DownwashBlockEntity extends BlockEntity implements BlockOwners.Owned {
    private DownwashSettings settings=DownwashSettings.DEFAULT;
    private java.util.UUID owner;
    public DownwashSettings settings(){return settings;}
    public int tilt(){return tilt;}
    @Override public java.util.UUID owner(){return owner;}
    @Override public void setOwner(java.util.UUID value){owner=value;setChanged();}
    public void configure(DownwashSettings value,int angle){
        settings=value;tilt=angle;setChanged();
        var state=getBlockState();var updated=state.setValue(DownwashBlock.VISIBLE,!settings.hideModel());
        level.setBlock(worldPosition,updated,Block.UPDATE_CLIENTS);
        level.sendBlockUpdated(worldPosition,state,updated,Block.UPDATE_CLIENTS);
    }
    private int tilt;
    public DownwashBlockEntity(BlockPos p,BlockState s){super(LightingBlocks.DOWNWASH_ENTITY.get(),p,s);}
    public Vec3 axis(){
        var facing=getBlockState().getValue(DownwashBlock.FACING);
        Vec3 forward=Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 tangent=facing.getAxis()==Direction.Axis.Y?new Vec3(0,0,-1):new Vec3(0,-1,0);
        double angle=Math.toRadians(tilt);
        return forward.scale(Math.cos(angle)).add(tangent.scale(Math.sin(angle)));
    }
    @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider p){super.saveAdditional(t,p);t.putInt("Tilt",tilt);t.put("WindSettings",settings.save());BlockOwners.save(t,owner);}
    @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider p){super.loadAdditional(t,p);tilt=Math.clamp(t.getInt("Tilt"),0,60)/20*20;settings=DownwashSettings.load(t.getCompound("WindSettings"));owner=BlockOwners.load(t);}
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p){return saveWithoutMetadata(p);}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
