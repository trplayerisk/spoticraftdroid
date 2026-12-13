package dev.spotifybridge.mod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.resources.Identifier;

public final class SpotifyBridgeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config cfg = Config.get();

        HudElementRegistry.attachElementBefore(
            VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("spotifybridge", "hud"),
            HudRenderer::render);

        WorldRenderEvents.AFTER_ENTITIES.register(LyricStage::render);

        // Gökyüzü rengi + arka plan parlaklığı: çizim durumu çıkarıldıktan sonra, çizimden önce.
        WorldRenderEvents.END_EXTRACTION.register(ctx -> {
            var sky = ctx.worldState().skyRenderState;
            sky.skyColor = SkyProbe.process(sky.skyColor);
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> Commands.register(dispatcher));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> BridgeClient.stop());

        if (cfg.autoConnect && !cfg.token.isBlank()) BridgeClient.start();
    }
}
