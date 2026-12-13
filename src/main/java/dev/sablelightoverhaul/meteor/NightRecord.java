package dev.sablelightoverhaul.meteor;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

final class NightRecord extends SavedData {
    long night=Long.MIN_VALUE;
    static final Factory<NightRecord> FACTORY=new Factory<>(NightRecord::new,(tag,provider)->{
        var value=new NightRecord();
        if(tag.contains("Night"))value.night=tag.getLong("Night");
        return value;
    },null);
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        tag.putLong("Night",night);
        return tag;
    }
}
