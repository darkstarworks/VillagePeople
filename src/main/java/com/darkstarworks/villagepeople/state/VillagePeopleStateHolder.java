package com.darkstarworks.villagepeople.state;

//? if >=1.21.11 {
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Attach our mob details to the data Minecraft draws from. */
public interface VillagePeopleStateHolder {
    VillagePeopleState villagePeople$getState();

    static VillagePeopleState of(LivingEntityRenderState state) {
        return ((VillagePeopleStateHolder) state).villagePeople$getState();
    }
}
//?}
