package com.terraformersmc.modmenu.api;

/**
 * Compile-only binary-compatible API stub for optional Mod Menu integration on Fabric.
 * Excluded from all built release jars so VillagePeople maintains zero external mod dependencies.
 */
public interface ModMenuApi {
    default ConfigScreenFactory<?> getModConfigScreenFactory() {
        return screen -> null;
    }
}
