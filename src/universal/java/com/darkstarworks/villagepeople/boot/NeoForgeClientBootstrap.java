package com.darkstarworks.villagepeople.boot;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Start the NeoForge version of the mod that fits your Minecraft version. */
@Mod(value = "villagepeople", dist = Dist.CLIENT)
public final class NeoForgeClientBootstrap {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagePeople");

    public NeoForgeClientBootstrap(IEventBus modBus, ModContainer container) {
        String prefix = VillagePeopleRuntime.packagePrefixFor("neoforge");
        if (prefix == null) {
            return;
        }
        String className = prefix + ".platform.neoforge.VillagePeopleNeoForgeClient";
        try {
            Class<?> implClass = Class.forName(className, true, NeoForgeClientBootstrap.class.getClassLoader());
            implClass.getDeclaredConstructor(IEventBus.class, ModContainer.class).newInstance(modBus, container);
        } catch (Throwable t) {
            LOGGER.error("[VillagePeople] Failed to initialize NeoForge target {}", className, t);
            throw new IllegalStateException("Failed to initialize VillagePeople NeoForge target: " + className, t);
        }
    }
}
