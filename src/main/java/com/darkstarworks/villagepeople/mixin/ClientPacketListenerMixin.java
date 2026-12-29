package com.darkstarworks.villagepeople.mixin;

import com.darkstarworks.villagepeople.state.ClientReactionTracker;
import com.darkstarworks.villagepeople.state.ClientTradingTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pass mob sounds, hearts and angry clouds on, so mobs react on any server. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Shadow
    private ClientLevel level;

    @Inject(method = "handleEntityEvent", at = @At("TAIL"))
    private void villagePeople$onEntityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (this.level != null) {
            ClientReactionTracker.onEntityEvent(packet.getEntity(this.level), packet.getEventId());
        }
    }

    @Inject(method = "handleSoundEvent", at = @At("TAIL"))
    private void villagePeople$onSoundEvent(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (this.level != null && packet.getSound() != null) {
            String path = villagePeople$soundPath(packet.getSound().value());
            ClientReactionTracker.onSoundAt(this.level, path, packet.getX(), packet.getY(), packet.getZ());
        }
    }

    @Inject(method = "handleSoundEntityEvent", at = @At("TAIL"))
    private void villagePeople$onSoundEntityEvent(ClientboundSoundEntityPacket packet, CallbackInfo ci) {
        if (this.level != null && packet.getSound() != null) {
            String path = villagePeople$soundPath(packet.getSound().value());
            ClientReactionTracker.onEntitySound(this.level, packet.getId(), path);
        }
    }

    @Inject(method = "handleMerchantOffers", at = @At("TAIL"))
    private void villagePeople$onMerchantOffers(ClientboundMerchantOffersPacket packet, CallbackInfo ci) {
        if (this.level != null) {
            ClientTradingTracker.onMerchantOffers(
                    this.level, packet.getContainerId(), packet.showProgress(), packet.getVillagerLevel()
            );
        }
    }

    @Unique
    private static String villagePeople$soundPath(SoundEvent event) {
        if (event == null) {
            return null;
        }
        //? if >=1.21.11 {
        return event.location().getPath();
        //?} else {
        /*return event.getLocation().getPath();
        *///?}
    }
}
