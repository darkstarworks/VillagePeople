package com.darkstarworks.villagepeople.platform.fabric;

//? if fabric {
import com.darkstarworks.villagepeople.VillagePeople;
import com.darkstarworks.villagepeople.config.VillagePeopleConfig;
import com.darkstarworks.villagepeople.config.VillagePeopleConfigScreen;
import com.darkstarworks.villagepeople.model.MobModelRegistry;
import com.darkstarworks.villagepeople.model.MobModelReloadListener;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
//?} else {
/*import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
*///?}
//? if >=1.21.11 {
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
//?} else {
/*import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;

public final class VillagePeopleFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        VillagePeople.initClient("Fabric");
        //? if >=26.1 {
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                MobModelReloadListener.RELOADER_ID,
                MobModelReloadListener.INSTANCE
        );
        //?} else if >=1.21.11 {
        /*ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloader(
                MobModelReloadListener.RELOADER_ID,
                MobModelReloadListener.INSTANCE
        );
        *///?} else {
        /*ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                MobModelReloadListener.INSTANCE
        );
        *///?}

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            //? if >=26.1 {
            dispatcher.register(ClientCommands.literal("villagepeople")
                    .then(ClientCommands.literal("status").executes(ctx -> {
                        ctx.getSource().sendFeedback(Component.translatable(
                                "command.villagepeople.status",
                                MobModelRegistry.modelCount(),
                                MobModelRegistry.generation(),
                                VillagePeopleConfig.resolveConfigPath().getFileName().toString()
                        ));
                        return 1;
                    }))
                    .then(ClientCommands.literal("reload").executes(ctx -> {
                        VillagePeople.reloadConfig();
                        Minecraft mc = ctx.getSource().getClient();
                        mc.execute(mc::reloadResourcePacks);
                        ctx.getSource().sendFeedback(Component.translatable("command.villagepeople.reloaded"));
                        return 1;
                    }))
                    .then(ClientCommands.literal("config").executes(ctx -> {
                        Minecraft mc = ctx.getSource().getClient();
                        mc.execute(() -> VillagePeopleConfigScreen.open(mc));
                        return 1;
                    }))
            );
            //?} else {
            /*dispatcher.register(ClientCommandManager.literal("villagepeople")
                    .then(ClientCommandManager.literal("status").executes(ctx -> {
                        ctx.getSource().sendFeedback(Component.translatable(
                                "command.villagepeople.status",
                                MobModelRegistry.modelCount(),
                                MobModelRegistry.generation(),
                                VillagePeopleConfig.resolveConfigPath().getFileName().toString()
                        ));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("reload").executes(ctx -> {
                        VillagePeople.reloadConfig();
                        Minecraft mc = ctx.getSource().getClient();
                        mc.execute(mc::reloadResourcePacks);
                        ctx.getSource().sendFeedback(Component.translatable("command.villagepeople.reloaded"));
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("config").executes(ctx -> {
                        Minecraft mc = ctx.getSource().getClient();
                        mc.execute(() -> VillagePeopleConfigScreen.open(mc));
                        return 1;
                    }))
            );
            *///?}
        });
    }
}
//?}
