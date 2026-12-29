package com.darkstarworks.villagepeople.boot;

import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Load only the changes made for your Minecraft version, and none on servers. */
public final class VillagePeopleMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagePeople");

    private boolean active;
    private String activeSlug;

    @Override
    public void onLoad(String mixinPackage) {
        if (!VillagePeopleRuntime.isClientSide()) {
            this.active = false;
            this.activeSlug = null;
            return;
        }
        String slug = VillagePeopleRuntime.activeSlug();
        String expectedPackage = slug != null ? VillagePeopleRuntime.packagePrefixForSlug(slug) + ".mixin" : null;
        this.active = expectedPackage != null && expectedPackage.equals(mixinPackage);
        this.activeSlug = this.active ? slug : null;
        if (this.active) {
            LOGGER.info("[VillagePeople] Universal JAR activating mixin set for {}", slug);
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return this.active;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        if (!this.active || this.activeSlug == null) {
            return Collections.emptyList();
        }
        return VillagePeopleRuntime.mixinsForSlug(this.activeSlug);
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
