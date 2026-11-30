package dev.noclip.backrooms.level5;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Client-side wiring for Level 5 ("Terror Hotel"), handling the 1-382 elevator floor screen. */
public final class Level5Client {
	private Level5Client() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Level5ElevatorPayload.Open.TYPE, (payload, ctx) -> {
			ctx.client().execute(() -> ctx.client().gui.setScreen(new Level5ElevatorScreen(payload.pos(), payload.warned13())));
		});
	}
}
