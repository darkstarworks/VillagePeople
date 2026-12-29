package com.darkstarworks.villagepeople.boot;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Start the Fabric version of the mod that fits your Minecraft version. */
public final class FabricClientBootstrap implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagePeople");

    @Override
    public void onInitializeClient() {
        String prefix = VillagePeopleRuntime.packagePrefixFor("fabric");
        if (prefix == null) {
            return;
        }
        String className = prefix + ".platform.fabric.VillagePeopleFabricClient";
        try {
            Class<?> implClass = Class.forName(className, true, FabricClientBootstrap.class.getClassLoader());
            ClientModInitializer delegate = (ClientModInitializer) implClass.getDeclaredConstructor().newInstance();
            delegate.onInitializeClient();
        } catch (Throwable t) {
            LOGGER.error("[VillagePeople] Failed to initialize Fabric target {}", className, t);
            throw new IllegalStateException("Failed to initialize VillagePeople Fabric target: " + className, t);
        }
    }
}
