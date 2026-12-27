package com.darkstarworks.villagepeople.state;

//? if >=1.21.11 {
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/**
 * Duck interface mixed into {@link LivingEntityRenderState} on Minecraft 1.21.11+ so every
 * supported mob carries a zero-allocation {@link VillagePeopleState} snapshot into deferred submission.
 */
public interface VillagePeopleStateHolder {
    VillagePeopleState villagePeople$getState();

    static VillagePeopleState of(LivingEntityRenderState state) {
        return ((VillagePeopleStateHolder) state).villagePeople$getState();
    }
}
//?}
