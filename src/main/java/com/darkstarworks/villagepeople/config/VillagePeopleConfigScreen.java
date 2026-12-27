package com.darkstarworks.villagepeople.config;

import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.model.MobModelRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Pure-vanilla, zero-dependency client configuration screen for VillagePeople.
 * Accessible via NeoForge's Mods -> Config button or {@code /villagepeople config} on both loaders.
 */
public final class VillagePeopleConfigScreen extends Screen {
    private static final int COL_WIDTH = 154;
    private static final int COL_GAP = 10;
    private static final int ROW_HEIGHT = 22;

    @Nullable
    private final Screen parent;

    public VillagePeopleConfigScreen(@Nullable Screen parent) {
        super(Component.translatable("screen.villagepeople.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        VillagePeopleConfig cfg = VillagePeople.config();
        int centerX = this.width / 2;
        int leftX = centerX - COL_WIDTH - (COL_GAP / 2);
        int rightX = centerX + (COL_GAP / 2);

        // Pixel-centered title & live reload status subtitle (compatible across 1.21.1 - 26.4.1)
        int titleW = this.font.width(this.title);
        this.addRenderableWidget(new StringWidget((this.width - titleW) / 2, 10, titleW, 12, this.title, this.font));

        Component subtitle = Component.translatable(
                "screen.villagepeople.config.subtitle",
                MobModelRegistry.modelCount(),
                MobModelRegistry.generation()
        ).withStyle(ChatFormatting.GRAY);
        int subW = this.font.width(subtitle);
        this.addRenderableWidget(new StringWidget((this.width - subW) / 2, 24, subW, 12, subtitle, this.font));

        int y = 42;
        // Row 1
        addToggle(leftX, y, "option.villagepeople.villagers", cfg.enableVillagers, v -> cfg.enableVillagers = v);
        addToggle(rightX, y, "option.villagepeople.profession_gear", cfg.enableProfessionGear, v -> cfg.enableProfessionGear = v);
        y += ROW_HEIGHT;

        // Row 2
        addToggle(leftX, y, "option.villagepeople.zombie_villagers", cfg.enableZombieVillagers, v -> cfg.enableZombieVillagers = v);
        addToggle(rightX, y, "option.villagepeople.level_badges", cfg.enableProfessionLevelBadges, v -> cfg.enableProfessionLevelBadges = v);
        y += ROW_HEIGHT;

        // Row 3
        addToggle(leftX, y, "option.villagepeople.wandering_trader", cfg.enableWanderingTrader, v -> cfg.enableWanderingTrader = v);
        addToggle(rightX, y, "option.villagepeople.biome_variants", cfg.enableBiomeVariants, v -> cfg.enableBiomeVariants = v);
        y += ROW_HEIGHT;

        // Row 4
        addToggle(leftX, y, "option.villagepeople.trader_llama", cfg.enableTraderLlama, v -> cfg.enableTraderLlama = v);
        addToggle(rightX, y, "option.villagepeople.face_animations", cfg.enableFaceAnimations, v -> cfg.enableFaceAnimations = v);
        y += ROW_HEIGHT;

        // Row 5
        addToggle(leftX, y, "option.villagepeople.iron_golem", cfg.enableIronGolem, v -> cfg.enableIronGolem = v);
        addToggle(rightX, y, "option.villagepeople.emissive_layers", cfg.enableEmissiveLayers, v -> cfg.enableEmissiveLayers = v);
        y += ROW_HEIGHT;

        // Row 6
        addToggle(leftX, y, "option.villagepeople.golem_emissive_eyes", cfg.enableIronGolemEmissiveEyes, v -> cfg.enableIronGolemEmissiveEyes = v);
        addToggle(rightX, y, "option.villagepeople.zombie_emissive_eyes", cfg.enableZombieVillagerEmissiveEyes, v -> cfg.enableZombieVillagerEmissiveEyes = v);

        int footerY = Math.min(this.height - 24, Math.max(y + 26, this.height - 28));
        this.addRenderableWidget(
                Button.builder(Component.translatable("button.villagepeople.reset"), btn -> resetDefaults())
                        .bounds(leftX, footerY, COL_WIDTH, 20)
                        .build()
        );
        this.addRenderableWidget(
                Button.builder(Component.translatable("button.villagepeople.done"), btn -> this.onClose())
                        .bounds(rightX, footerY, COL_WIDTH, 20)
                        .build()
        );
    }

    private void addToggle(int x, int y, String langKey, boolean initialValue, Consumer<Boolean> setter) {
        CycleButton<Boolean> button = CycleButton.onOffBuilder(initialValue)
                .create(x, y, COL_WIDTH, 20, Component.translatable(langKey), (btn, val) -> setter.accept(val));
        button.setTooltip(Tooltip.create(Component.translatable(langKey + ".tooltip")));
        this.addRenderableWidget(button);
    }

    private void resetDefaults() {
        VillagePeopleConfig cfg = VillagePeople.config();
        cfg.resetDefaults();
        cfg.save();
        setScreen(Minecraft.getInstance(), new VillagePeopleConfigScreen(this.parent));
    }

    @Override
    public void onClose() {
        VillagePeople.config().save();
        setScreen(Minecraft.getInstance(), this.parent);
    }

    public static void open(Minecraft mc) {
        //? if >=26.4 {
        mc.gui.setScreen(new VillagePeopleConfigScreen(mc.gui.screen()));
        //?} else {
        /*mc.setScreen(new VillagePeopleConfigScreen(mc.screen));
        *///?}
    }

    private static void setScreen(Minecraft mc, @Nullable Screen screen) {
        //? if >=26.4 {
        mc.gui.setScreen(screen);
        //?} else {
        /*mc.setScreen(screen);
        *///?}
    }
}
