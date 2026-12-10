package dev.noclip.backrooms.org.meg;

import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.headquarters.Departure;
import dev.noclip.backrooms.headquarters.Headquarters;
import net.minecraft.resources.Identifier;

/**
 * M.E.G.'s headquarters (docs/1-遊戲玩法/組織與總部維度.md): the institute that stood in the Frontrooms until 2026-12-01,
 * moved with its grounds' wall, forecourt and avenue to the middle of M.E.G.'s zone of the headquarters dimension. Its
 * ways in are the doors in M.E.G.'s outposts (Level 1's First Light, Level 3's Base Gamma, Level 4's Base Omega, Level 8's Empty Nest); its
 * transport pads are the way out. Everything for it lives in this package; the rest of the mod only calls
 * {@link #register()}.
 */
public final class MegHeadquarters {
	private MegHeadquarters() {
	}

	public static Identifier id(String path) {
		return BackroomsMod.id(path);
	}

	public static void register() {
		MegBlocks.register();
		InstituteProps.register();
		Headquarters.registerZone("meg", new MegZone());
		Departure.addPads(state -> state.is(MegBlocks.TRANSPORT_PAD));
		Institute.register();
	}
}
