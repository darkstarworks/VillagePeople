package com.darkstarworks.villagepeople.platform.neoforge;

//? if neoforge && >=1.21.11 {
/*import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.config.VillagePeopleConfig;
import com.darkstarworks.villagepeople.config.VillagePeopleConfigScreen;
import com.darkstarworks.villagepeople.model.MobModelRegistry;
import com.darkstarworks.villagepeople.model.MobModelReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = VillagePeople.MOD_ID, dist = Dist.CLIENT)
public final class VillagePeopleNeoForgeClient {
    public VillagePeopleNeoForgeClient(IEventBus modBus, ModContainer container) {
        VillagePeople.initClient("NeoForge");
        modBus.addListener(this::onAddClientReloadListeners);
        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> new VillagePeopleConfigScreen(parent)
        );
    }

    private void onAddClientReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(MobModelReloadListener.RELOADER_ID, MobModelReloadListener.INSTANCE);
    }

    private void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("villagepeople")
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.translatable(
                            "command.villagepeople.status",
                            MobModelRegistry.modelCount(),
                            MobModelRegistry.generation(),
                            VillagePeopleConfig.resolveConfigPath().getFileName().toString()
                    ), false);
                    return 1;
                }))
                .then(Commands.literal("reload").executes(ctx -> {
                    VillagePeople.reloadConfig();
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(mc::reloadResourcePacks);
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.villagepeople.reloaded"), false);
                    return 1;
                }))
                .then(Commands.literal("config").executes(ctx -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> VillagePeopleConfigScreen.open(mc));
                    return 1;
                }))
        );
    }
}
*///?} else if neoforge {
/*import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.config.VillagePeopleConfig;
import com.darkstarworks.villagepeople.config.VillagePeopleConfigScreen;
import com.darkstarworks.villagepeople.model.MobModelRegistry;
import com.darkstarworks.villagepeople.model.MobModelReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = VillagePeople.MOD_ID, dist = Dist.CLIENT)
public final class VillagePeopleNeoForgeClient {
    public VillagePeopleNeoForgeClient(IEventBus modBus, ModContainer container) {
        VillagePeople.initClient("NeoForge");
        modBus.addListener(this::onRegisterClientReloadListeners);
        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> new VillagePeopleConfigScreen(parent)
        );
    }

    private void onRegisterClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(MobModelReloadListener.INSTANCE);
    }

    private void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("villagepeople")
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.translatable(
                            "command.villagepeople.status",
                            MobModelRegistry.modelCount(),
                            MobModelRegistry.generation(),
                            VillagePeopleConfig.resolveConfigPath().getFileName().toString()
                    ), false);
                    return 1;
                }))
                .then(Commands.literal("reload").executes(ctx -> {
                    VillagePeople.reloadConfig();
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(mc::reloadResourcePacks);
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.villagepeople.reloaded"), false);
                    return 1;
                }))
                .then(Commands.literal("config").executes(ctx -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> VillagePeopleConfigScreen.open(mc));
                    return 1;
                }))
        );
    }
}
*///?}
