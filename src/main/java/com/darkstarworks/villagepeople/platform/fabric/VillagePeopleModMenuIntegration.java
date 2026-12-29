package com.darkstarworks.villagepeople.platform.fabric;

//? if fabric {
import com.darkstarworks.villagepeople.config.VillagePeopleConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Optional Mod Menu integration entrypoint on Fabric.
 * Only loaded by Fabric Loader when Mod Menu is installed; zero runtime dependency otherwise.
 */
public final class VillagePeopleModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return VillagePeopleConfigScreen::new;
    }
}
//?}
