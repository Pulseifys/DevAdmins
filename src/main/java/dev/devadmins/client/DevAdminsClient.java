package dev.devadmins.client;

import dev.devadmins.DevAdmins;
import dev.devadmins.ModEntities;
import dev.devadmins.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class DevAdminsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Payloads.NightmareState.ID,
			(payload, context) -> context.client().execute(() -> ClientState.onState(payload.mode(), payload.ticks())));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Glitch.ID,
			(payload, context) -> context.client().execute(() -> ClientState.glitch(payload.kind(), payload.ticks())));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Scare.ID,
			(payload, context) -> context.client().execute(() -> ClientState.scare(payload.kind())));

		ClientTickEvents.END_CLIENT_TICK.register(ClientState::tick);
		HudRenderCallback.EVENT.register(Overlay::render);

		EntityRendererRegistry.register(ModEntities.ADMINISTRATION,
			ctx -> new AdminRenderer<>(ctx, Identifier.of(DevAdmins.MOD_ID, "textures/entity/administration.png")));
		EntityRendererRegistry.register(ModEntities.DEV,
			ctx -> new AdminRenderer<>(ctx, Identifier.of(DevAdmins.MOD_ID, "textures/entity/dev.png")));

		// washed-out "old world" block textures, on by default, can be switched off in the resource pack screen
		FabricLoader.getInstance().getModContainer(DevAdmins.MOD_ID).ifPresent(container ->
			ResourceManagerHelper.registerBuiltinResourcePack(
				Identifier.of(DevAdmins.MOD_ID, "oldworld"), container,
				Text.literal("DevAdmins: Old World"), ResourcePackActivationType.DEFAULT_ENABLED));
	}
}
