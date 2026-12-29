package com.darkstarworks.villagepeople.boot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Find out which mod loader and Minecraft version the game runs on. */
public final class VillagePeopleRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagePeople");
    private static final String BASE_PACKAGE = "com.darkstarworks.villagepeople";

    private static volatile String cachedLoader;
    private static volatile Boolean cachedClientSide;

    private VillagePeopleRuntime() {}

    public static boolean isClientSide() {
        Boolean cached = cachedClientSide;
        if (cached != null) {
            return cached;
        }
        boolean client = detectClientSide();
        cachedClientSide = client;
        return client;
    }

    public static String detectLoader() {
        String cached = cachedLoader;
        if (cached != null) {
            return cached;
        }
        String detected = null;
        if (isFabricPresent()) {
            detected = "fabric";
        } else if (isNeoForgePresent()) {
            detected = "neoforge";
        }
        if (detected != null) {
            cachedLoader = detected;
        }
        return detected;
    }

    public static String activeSlug() {
        String loader = detectLoader();
        return loader != null ? slugForLoader(loader) : null;
    }

    public static String slugForLoader(String loader) {
        String mcVersion = detectMinecraftVersion(loader);
        if (mcVersion == null) {
            LOGGER.error("[VillagePeople] Unable to determine Minecraft version for loader '{}'.", loader);
            return null;
        }
        String slug = resolveTargetSlug(loader, mcVersion);
        if (slug == null) {
            LOGGER.error(
                    "[VillagePeople] Unsupported Minecraft version '{}' for universal JAR on {} "
                            + "(supported: 1.21.1, 1.21.11, 26.1, 26.4.x).",
                    mcVersion, loader
            );
        }
        return slug;
    }

    public static String activePackagePrefix() {
        String slug = activeSlug();
        return slug != null ? packagePrefixForSlug(slug) : null;
    }

    public static String packagePrefixFor(String loader) {
        String slug = slugForLoader(loader);
        return slug != null ? packagePrefixForSlug(slug) : null;
    }

    public static String packagePrefixForSlug(String slug) {
        return BASE_PACKAGE + ".v_" + slug;
    }

    public static String resolveTargetSlug(String loader, String mcVersion) {
        if (loader == null || mcVersion == null) {
            return null;
        }
        String normalizedLoader = loader.trim().toLowerCase(Locale.ROOT);
        if (!"fabric".equals(normalizedLoader) && !"neoforge".equals(normalizedLoader)) {
            return null;
        }
        String v = mcVersion.trim();
        if (v.isEmpty()) {
            return null;
        }
        if ("1.21.1".equals(v)) {
            return "1_21_1_" + normalizedLoader;
        }
        if ("1.21.11".equals(v) || v.startsWith("1.21.11.") || v.startsWith("1.21.11-")) {
            return "1_21_11_" + normalizedLoader;
        }
        if ("26.1".equals(v) || v.startsWith("26.1.") || v.startsWith("26.1-")) {
            return "26_1_" + normalizedLoader;
        }
        if ("26.4.1".equals(v) || v.startsWith("26.4.") || "26.4".equals(v) || v.startsWith("26.4-")) {
            return "26_4_1_" + normalizedLoader;
        }
        return null;
    }

    public static List<String> mixinsForSlug(String slug) {
        if (slug == null) {
            return List.of();
        }
        if (slug.startsWith("1_21_1_")) {
            return List.of("LivingEntityRendererMixin", "ClientPacketListenerMixin");
        }
        return List.of("LivingEntityRenderStateMixin", "LivingEntityRendererMixin", "ClientPacketListenerMixin");
    }

    private static boolean isFabricPresent() {
        try {
            Class<?> fabricLoader = Class.forName("net.fabricmc.loader.api.FabricLoader");
            Object instance = fabricLoader.getMethod("getInstance").invoke(null);
            return instance != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isNeoForgePresent() {
        try {
            Class.forName("net.neoforged.fml.loading.FMLLoader");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean detectClientSide() {
        try {
            Class<?> fabricLoader = Class.forName("net.fabricmc.loader.api.FabricLoader");
            Object instance = fabricLoader.getMethod("getInstance").invoke(null);
            if (instance != null) {
                Object envType = fabricLoader.getMethod("getEnvironmentType").invoke(instance);
                return "CLIENT".equals(String.valueOf(envType));
            }
        } catch (Throwable ignored) {
            // Try NeoForge next.
        }

        // Ask NeoForge in the new way first, then in the 1.21.1 way.
        try {
            Class<?> fmlLoader = Class.forName("net.neoforged.fml.loading.FMLLoader");
            Object dist = null;
            try {
                Method getCurrent = fmlLoader.getMethod("getCurrent");
                Object current = getCurrent.invoke(null);
                if (current != null) {
                    dist = fmlLoader.getMethod("getDist").invoke(current);
                }
            } catch (NoSuchMethodException e) {
                dist = fmlLoader.getMethod("getDist").invoke(null);
            }
            if (dist != null) {
                return "CLIENT".equals(String.valueOf(dist));
            }
        } catch (Throwable ignored) {
            // Try the last way below.
        }

        try {
            Class<?> fmlEnv = Class.forName("net.neoforged.fml.loading.FMLEnvironment");
            Object dist;
            try {
                dist = fmlEnv.getMethod("getDist").invoke(null);
            } catch (NoSuchMethodException e) {
                Field field = fmlEnv.getField("dist");
                dist = field.get(null);
            }
            if (dist != null) {
                return "CLIENT".equals(String.valueOf(dist));
            }
        } catch (Throwable ignored) {
            // Treat it as a server when nothing answers.
        }
        return false;
    }

    private static String detectMinecraftVersion(String loader) {
        if ("fabric".equals(loader)) {
            return detectFabricMinecraftVersion();
        }
        if ("neoforge".equals(loader)) {
            return detectNeoForgeMinecraftVersion();
        }
        return null;
    }

    private static String detectFabricMinecraftVersion() {
        try {
            Class<?> fabricLoader = Class.forName("net.fabricmc.loader.api.FabricLoader");
            Class<?> modContainerClass = Class.forName("net.fabricmc.loader.api.ModContainer");
            Class<?> modMetadataClass = Class.forName("net.fabricmc.loader.api.metadata.ModMetadata");
            Class<?> versionClass = Class.forName("net.fabricmc.loader.api.Version");

            Object instance = fabricLoader.getMethod("getInstance").invoke(null);
            Object optObj = fabricLoader.getMethod("getModContainer", String.class).invoke(instance, "minecraft");
            if (optObj instanceof Optional<?> opt && opt.isPresent()) {
                Object container = opt.get();
                Object metadata = modContainerClass.getMethod("getMetadata").invoke(container);
                Object version = modMetadataClass.getMethod("getVersion").invoke(metadata);
                Object friendly = versionClass.getMethod("getFriendlyString").invoke(version);
                return friendly != null ? friendly.toString() : null;
            }
        } catch (Throwable t) {
            LOGGER.error("[VillagePeople] Failed to read Minecraft version from Fabric Loader.", t);
        }
        return null;
    }

    private static String detectNeoForgeMinecraftVersion() {
        try {
            Class<?> fmlLoader = Class.forName("net.neoforged.fml.loading.FMLLoader");
            Class<?> versionInfoClass = Class.forName("net.neoforged.fml.loading.VersionInfo");
            Object versionInfo = null;
            try {
                Method getCurrent = fmlLoader.getMethod("getCurrent");
                Object current = getCurrent.invoke(null);
                if (current != null) {
                    versionInfo = fmlLoader.getMethod("getVersionInfo").invoke(current);
                }
            } catch (NoSuchMethodException e) {
                versionInfo = fmlLoader.getMethod("versionInfo").invoke(null);
            }
            if (versionInfo != null) {
                Object mcVersion = versionInfoClass.getMethod("mcVersion").invoke(versionInfo);
                return mcVersion != null ? mcVersion.toString() : null;
            }
        } catch (Throwable t) {
            LOGGER.error("[VillagePeople] Failed to read Minecraft version from NeoForge FML.", t);
        }
        return null;
    }
}
