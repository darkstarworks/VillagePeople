package com.darkstarworks.villagepeople.platform.fabric;

//? if fabric {
import com.darkstarworks.villagepeople.config.VillagePeopleConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Open the settings from Mod Menu, if it is installed. */
public final class VillagePeopleModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return VillagePeopleConfigScreen::new;
    }
}
//?}
