package com.darkstarworks.villagepeople;

import com.darkstarworks.villagepeople.config.VillagePeopleConfig;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VillagePeople {
    public static final String MOD_ID = "villagepeople";
    public static final String MOD_NAME = "VillagePeople";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private static volatile VillagePeopleConfig config = new VillagePeopleConfig();

    private VillagePeople() {}

    //? if >=1.21.11 {
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
    //?} else {
    /*public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
    *///?}

    public static void initClient(String loaderName) {
        config = VillagePeopleConfig.loadOrCreate();
        LOGGER.info("{} client initialized ({})", MOD_NAME, loaderName);
    }

    public static VillagePeopleConfig config() {
        return config;
    }

    public static void reloadConfig() {
        config = VillagePeopleConfig.loadOrCreate();
    }
}
