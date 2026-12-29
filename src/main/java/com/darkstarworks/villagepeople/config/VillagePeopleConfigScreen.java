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
 * Pure-vanilla, zero-dependency 3-tab client configuration screen for VillagePeople.
 * Accessible via NeoForge's Mods -> Config button or {@code /villagepeople config} on both loaders.
 */
public final class VillagePeopleConfigScreen extends Screen {
    private static final int COL_WIDTH = 154;
    private static final int COL_GAP = 10;
    private static final int ROW_HEIGHT = 22;
    private static final int TAB_FRIENDLY = 0;
    private static final int TAB_RAIDERS = 1;
    private static final int TAB_FEATURES = 2;

    @Nullable
    private final Screen parent;
    private final int activeTab;

    public VillagePeopleConfigScreen(@Nullable Screen parent) {
        this(parent, TAB_FRIENDLY);
    }

    private VillagePeopleConfigScreen(@Nullable Screen parent, int activeTab) {
        super(Component.translatable("screen.villagepeople.config.title"));
        this.parent = parent;
        this.activeTab = activeTab;
    }

    @Override
    protected void init() {
        VillagePeopleConfig cfg = VillagePeople.config();
        int centerX = this.width / 2;
        int leftX = centerX - COL_WIDTH - (COL_GAP / 2);
        int rightX = centerX + (COL_GAP / 2);

        // Pixel-centered title & live reload status subtitle (compatible across 1.21.1 - 26.4.1)
        int titleW = this.font.width(this.title);
        this.addRenderableWidget(new StringWidget((this.width - titleW) / 2, 8, titleW, 12, this.title, this.font));

        Component subtitle = Component.translatable(
                "screen.villagepeople.config.subtitle",
                MobModelRegistry.modelCount(),
                MobModelRegistry.generation()
        ).withStyle(ChatFormatting.GRAY);
        int subW = this.font.width(subtitle);
        this.addRenderableWidget(new StringWidget((this.width - subW) / 2, 22, subW, 12, subtitle, this.font));

        // 3-tab selector bar aligned cleanly to the 318px two-column grid (103 + 4 + 104 + 4 + 103)
        int tabY = 38;
        int tabGap = 4;
        int tabW1 = 103;
        int tabW2 = 104;
        int tabW3 = 103;

        Button friendlyTab = Button.builder(Component.translatable("tab.villagepeople.friendly"), btn -> switchTab(TAB_FRIENDLY))
                .bounds(leftX, tabY, tabW1, 18)
                .build();
        friendlyTab.active = this.activeTab != TAB_FRIENDLY;
        this.addRenderableWidget(friendlyTab);

        Button raidersTab = Button.builder(Component.translatable("tab.villagepeople.raiders"), btn -> switchTab(TAB_RAIDERS))
                .bounds(leftX + tabW1 + tabGap, tabY, tabW2, 18)
                .build();
        raidersTab.active = this.activeTab != TAB_RAIDERS;
        this.addRenderableWidget(raidersTab);

        Button featuresTab = Button.builder(Component.translatable("tab.villagepeople.features"), btn -> switchTab(TAB_FEATURES))
                .bounds(leftX + tabW1 + tabGap + tabW2 + tabGap, tabY, tabW3, 18)
                .build();
        featuresTab.active = this.activeTab != TAB_FEATURES;
        this.addRenderableWidget(featuresTab);

        int y = 64;
        if (this.activeTab == TAB_FRIENDLY) {
            addToggle(leftX, y, "option.villagepeople.villagers", cfg.enableVillagers, v -> cfg.enableVillagers = v);
            addToggle(rightX, y, "option.villagepeople.zombie_villagers", cfg.enableZombieVillagers, v -> cfg.enableZombieVillagers = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.wandering_trader", cfg.enableWanderingTrader, v -> cfg.enableWanderingTrader = v);
            addToggle(rightX, y, "option.villagepeople.trader_llama", cfg.enableTraderLlama, v -> cfg.enableTraderLlama = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.llama", cfg.enableLlama, v -> cfg.enableLlama = v);
            addToggle(rightX, y, "option.villagepeople.cat", cfg.enableCat, v -> cfg.enableCat = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.iron_golem", cfg.enableIronGolem, v -> cfg.enableIronGolem = v);
            addToggle(rightX, y, "option.villagepeople.copper_golem", cfg.enableCopperGolem, v -> cfg.enableCopperGolem = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.snow_golem", cfg.enableSnowGolem, v -> cfg.enableSnowGolem = v);
            addToggle(rightX, y, "option.villagepeople.allay", cfg.enableAllay, v -> cfg.enableAllay = v);
        } else if (this.activeTab == TAB_RAIDERS) {
            addToggle(leftX, y, "option.villagepeople.witch", cfg.enableWitch, v -> cfg.enableWitch = v);
            addToggle(rightX, y, "option.villagepeople.pillager", cfg.enablePillager, v -> cfg.enablePillager = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.vindicator", cfg.enableVindicator, v -> cfg.enableVindicator = v);
            addToggle(rightX, y, "option.villagepeople.evoker", cfg.enableEvoker, v -> cfg.enableEvoker = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.illusioner", cfg.enableIllusioner, v -> cfg.enableIllusioner = v);
            addToggle(rightX, y, "option.villagepeople.ravager", cfg.enableRavager, v -> cfg.enableRavager = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.vex", cfg.enableVex, v -> cfg.enableVex = v);
        } else {
            addToggle(leftX, y, "option.villagepeople.profession_gear", cfg.enableProfessionGear, v -> cfg.enableProfessionGear = v);
            addToggle(rightX, y, "option.villagepeople.level_badges", cfg.enableProfessionLevelBadges, v -> cfg.enableProfessionLevelBadges = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.biome_variants", cfg.enableBiomeVariants, v -> cfg.enableBiomeVariants = v);
            addToggle(rightX, y, "option.villagepeople.face_animations", cfg.enableFaceAnimations, v -> cfg.enableFaceAnimations = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.sound_reactions", cfg.enableSoundReactions, v -> cfg.enableSoundReactions = v);
            addToggle(rightX, y, "option.villagepeople.emissive_layers", cfg.enableEmissiveLayers, v -> cfg.enableEmissiveLayers = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.golem_emissive_eyes", cfg.enableIronGolemEmissiveEyes, v -> cfg.enableIronGolemEmissiveEyes = v);
            addToggle(rightX, y, "option.villagepeople.zombie_emissive_eyes", cfg.enableZombieVillagerEmissiveEyes, v -> cfg.enableZombieVillagerEmissiveEyes = v);
            y += ROW_HEIGHT;

            addToggle(leftX, y, "option.villagepeople.ravager_emissive_eyes", cfg.enableRavagerEmissiveEyes, v -> cfg.enableRavagerEmissiveEyes = v);
            addToggle(rightX, y, "option.villagepeople.spirit_emissive_glow", cfg.enableSpiritEmissiveGlow, v -> cfg.enableSpiritEmissiveGlow = v);
        }

        int footerY = Math.min(this.height - 24, Math.max(y + 28, this.height - 28));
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

    private void switchTab(int tab) {
        setScreen(Minecraft.getInstance(), new VillagePeopleConfigScreen(this.parent, tab));
    }

    private void resetDefaults() {
        VillagePeopleConfig cfg = VillagePeople.config();
        cfg.resetDefaults();
        cfg.save();
        setScreen(Minecraft.getInstance(), new VillagePeopleConfigScreen(this.parent, this.activeTab));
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
