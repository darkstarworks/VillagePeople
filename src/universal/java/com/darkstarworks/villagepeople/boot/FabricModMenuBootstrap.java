package com.darkstarworks.villagepeople.boot;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Open the settings from Mod Menu for your Minecraft version. */
public final class FabricModMenuBootstrap implements ModMenuApi {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagePeople");

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        String prefix = VillagePeopleRuntime.packagePrefixFor("fabric");
        if (prefix == null) {
            return ModMenuApi.super.getModConfigScreenFactory();
        }
        String className = prefix + ".platform.fabric.VillagePeopleModMenuIntegration";
        try {
            Class<?> implClass = Class.forName(className, true, FabricModMenuBootstrap.class.getClassLoader());
            ModMenuApi delegate = (ModMenuApi) implClass.getDeclaredConstructor().newInstance();
            return delegate.getModConfigScreenFactory();
        } catch (Throwable t) {
            LOGGER.error("[VillagePeople] Failed to initialize Fabric Mod Menu integration {}", className, t);
            return ModMenuApi.super.getModConfigScreenFactory();
        }
    }
}
