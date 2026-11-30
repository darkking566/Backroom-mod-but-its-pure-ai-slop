package dev.noclip.backrooms.core.org;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Opens an organization's screen when the server says so, or refreshes the one already open. */
public final class OrgClient {
	private OrgClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(OrgViewPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof OrgScreen open && open.org().equals(payload.org())) open.update(payload);
			else context.client().gui.setScreen(new OrgScreen(payload));
		});
	}
}
