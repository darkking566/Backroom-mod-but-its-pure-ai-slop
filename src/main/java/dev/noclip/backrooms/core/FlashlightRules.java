package dev.noclip.backrooms.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Per-level flashlight suppression hooks (e.g. Level 6 "Lights Out" 2A beam compression and contact-failure flicker).
 * Lives in {@code core} so {@code level0/FlashlightLight} and client {@code core/look/Look} never depend on concrete
 * deeper level packages.
 */
public final class FlashlightRules {
	public record BeamModifier(
			double maxRange,
			int maxLightLevel,
			boolean contactFlicker,
			float clientStrengthScale) {
	}

	@FunctionalInterface
	public interface Rule {
		@Nullable BeamModifier evaluate(Level level, Player player, boolean infinite);
	}

	private static final Map<String, Rule> RULES = new ConcurrentHashMap<>();
	private static final Map<String, Integer> DRAIN = new ConcurrentHashMap<>();

	private FlashlightRules() {
	}

	public static void register(String levelKey, Rule rule) {
		RULES.put(levelKey, rule);
	}

	/** Battery spent per second of light on this level (1 elsewhere): Level 8's entropy drains it faster. */
	public static void registerDrain(String levelKey, int perSecond) {
		DRAIN.put(levelKey, perSecond);
	}

	public static int drain(@Nullable Level level) {
		String key = level == null ? null : BackroomsDimensions.key(level);
		return key == null ? 1 : DRAIN.getOrDefault(key, 1);
	}

	public static @Nullable BeamModifier evaluate(@Nullable Level level, @Nullable Player player, boolean infinite) {
		if (level == null || player == null) return null;
		String key = BackroomsDimensions.key(level);
		if (key == null) return null;
		Rule rule = RULES.get(key);
		return rule == null ? null : rule.evaluate(level, player, infinite);
	}
}
