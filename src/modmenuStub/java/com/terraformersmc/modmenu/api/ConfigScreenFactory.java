package com.terraformersmc.modmenu.api;

import net.minecraft.client.gui.screens.Screen;

/**
 * Compile-only binary-compatible API stub for optional Mod Menu integration on Fabric.
 * Excluded from all built release jars so VillagePeople maintains zero external mod dependencies.
 */
@FunctionalInterface
public interface ConfigScreenFactory<S extends Screen> {
    S create(Screen parent);
}
