package com.terraformersmc.modmenu.api;

/** Stand in for Mod Menu while building; never ends up in the jar. */
public interface ModMenuApi {
    default ConfigScreenFactory<?> getModConfigScreenFactory() {
        return screen -> null;
    }
}
