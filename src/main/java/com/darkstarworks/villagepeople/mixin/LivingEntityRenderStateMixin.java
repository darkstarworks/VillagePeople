package com.darkstarworks.villagepeople.mixin;

//? if >=1.21.11 {
import com.darkstarworks.villagepeople.state.VillagePeopleState;
import com.darkstarworks.villagepeople.state.VillagePeopleStateHolder;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements VillagePeopleStateHolder {
    @Unique
    private final VillagePeopleState villagePeople$state = new VillagePeopleState();

    @Override
    public VillagePeopleState villagePeople$getState() {
        return this.villagePeople$state;
    }
}
//?}
