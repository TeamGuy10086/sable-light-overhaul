package dev.sablelightoverhaul.lighting;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

/** Redstone drives emission; right-click edits persistent per-generator settings. */
public final class DownwashBlock extends DirectionalBlock implements EntityBlock {
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty VISIBLE=net.minecraft.world.level.block.state.properties.BooleanProperty.create("visible");
    public static final MapCodec<DownwashBlock> CODEC=MapCodec.unit(DownwashBlock::new);
    public DownwashBlock(){super(Properties.of().strength(3.5f).noOcclusion());registerDefaultState(stateDefinition.any()
        .setValue(VISIBLE,true).setValue(FACING,Direction.DOWN).setValue(BlockStateProperties.POWERED,false));}
    @Override public MapCodec<DownwashBlock> codec(){return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,BlockStateProperties.POWERED,VISIBLE);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState()
        .setValue(FACING,c.getNearestLookingDirection()).setValue(BlockStateProperties.POWERED,c.getLevel().hasNeighborSignal(c.getClickedPos()));}
    @Override protected void neighborChanged(BlockState s,Level l,BlockPos p,Block b,BlockPos from,boolean moved){power(s,l,p);}
    @Override protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moved){if(!old.is(this))power(s,l,p);}
    private static void power(BlockState s,Level l,BlockPos p){if(!l.isClientSide){boolean on=l.hasNeighborSignal(p);
        if(on!=s.getValue(BlockStateProperties.POWERED))l.setBlock(p,s.setValue(BlockStateProperties.POWERED,on),Block.UPDATE_CLIENTS);}}
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit){
        if(player instanceof net.minecraft.server.level.ServerPlayer server && l.getBlockEntity(p) instanceof DownwashBlockEntity be && BlockOwners.canEdit(player,l,p))DownwashSettingsPayload.open(server,be);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected RenderShape getRenderShape(BlockState state){return state.getValue(VISIBLE)?RenderShape.MODEL:RenderShape.INVISIBLE;}
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack stack){super.setPlacedBy(level,pos,state,placer,stack);BlockOwners.placed(level,pos,placer);}
    @Override protected BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override protected BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACING)));}
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new DownwashBlockEntity(p,s);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> type){
        return l.isClientSide && type==LightingBlocks.DOWNWASH_ENTITY.get()? (world,pos,state,be)->{
            if(state.getValue(BlockStateProperties.POWERED))dev.sablelightoverhaul.SableLightOverhaul.downwashTicker.accept((DownwashBlockEntity)be);
        }:null;
    }
}
