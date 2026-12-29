package com.terraformersmc.modmenu.api;

import net.minecraft.client.gui.screens.Screen;

/** Stand in for Mod Menu while building; never ends up in the jar. */
@FunctionalInterface
public interface ConfigScreenFactory<S extends Screen> {
    S create(Screen parent);
}
