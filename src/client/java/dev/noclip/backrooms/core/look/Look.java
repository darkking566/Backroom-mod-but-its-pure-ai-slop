package dev.noclip.backrooms.core.look;

import com.mojang.blaze3d.platform.InputConstants;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.level0.FlashlightItem;
import dev.noclip.backrooms.mixin.client.GameRendererAccess;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * The Backrooms visual atmosphere, decoupled cleanly into independent layers:
 * <ul>
 *   <li><b>Backrooms darkness &amp; fog</b> ({@link #darken}, {@link #falloff}): active throughout Backrooms levels
 *       whenever Iris shaders are OFF, independent of F7 — turning off the VHS filter never turns the world bright and foggy.</li>
 *   <li><b>Non-shader lamp bloom &amp; real-time flashlight spotlight</b> ({@code shaders/post/camcorder.fsh}):
 *       keeps glowing lamps luminous and projects a smooth, zero-stutter directional flashlight beam cone.</li>
 *   <li><b>VHS camcorder filter</b> (toggled instantaneously via F7): flips a single pixel flag in the 4x1
 *       {@code ClockSampler} texture with 0ms latency (zero GPU pipeline reloads). Automatically steps back when
 *       Iris shaders are active so shader packs and labPBR never collide with double post-processing.</li>
 * </ul>
 */
public final class Look {
	public static final Identifier PACK = BackroomsMod.id("realistic");
	public static final Identifier CAMCORDER = BackroomsMod.id("camcorder");
	private static final Identifier CLOCK = BackroomsMod.id("textures/effect/camcorder_clock.png");
	private static final RandomSource RANDOM = RandomSource.create();
	private static KeyMapping toggle;
	private static DynamicTexture clock;
	private static boolean enabled = false; // 預設關，按 F7 開（2026-12-08 使用者決定）
	/** Test/audit-only switch for taking 1080p full-lit structural audit screenshots (*_lit_audit.png). */
	private static boolean litAuditMode = false;
	private static int ticks, recording;

	// Smoothed client-side flashlight projection state
	private static float smoothStrength = 0.0F;
	private static float smoothCenterX = 0.5F;
	private static float smoothCenterY = 0.5F;
	private static float smoothDist = 0.45F;
	private static float smoothInfinite = 0.0F;

	// Cached optional Iris reflection hook (zero hard dependency on Iris)
	private static boolean irisChecked;
	private static Object irisApi;
	private static Method irisIsShaderInUse;

	/**
	 * Per-level fog distances and non-shader lightmap falloff, calibrated for 5-block ceiling headroom so unlit areas
	 * stay deeply dark while lit 5-block lamp pools keep warm contrast and luminous fixtures.
	 */
	record Mood(int start, int end, float falloff) {
		static final Mood LEVEL_0 = new Mood(6, 30, 0.16F), LEVEL_3 = new Mood(6, 32, 0.12F),
				LEVEL_4 = new Mood(16, 62, 0.05F), LEVEL_5 = new Mood(14, 48, 0.07F),
				LEVEL_5_BOILER = new Mood(6, 28, 0.13F),
				LEVEL_6_UPPER = new Mood(8, 34, 0.12F), LEVEL_6_MID = new Mood(2, 9, 0.35F),
				LEVEL_6_LOWER = new Mood(2, 8, 0.38F), LEVEL_7 = new Mood(14, 72, 0.08F), LEVEL_9 = new Mood(4, 40, 0.13F),
				LEVEL_10 = new Mood(36, 176, 0.05F),
				/** Level 11: an ordinary sky over an endless city; vanilla's day and night fog colour, only a city haze. */
				LEVEL_11 = new Mood(288, 640, 0.02F),
				/** Level 12: everything lit, no visible lamp; a white haze eats the distance (docs/5-樓層/019-Level12-矩陣.md 二.2). */
				LEVEL_12 = new Mood(40, 150, 0.0F),
				/** Level 13: dim apartment corridors with distant end-of-hall shadow (docs/5-樓層/019b-Level13-溫水煮青蛙.md 二.3). */
				LEVEL_13 = new Mood(10, 44, 0.11F),
				/** Level 13_fd: floating glasshouse wrapped in soft pale-green fog (docs/5-樓層/019c-Level13_fd-幻境溫室.md 三). */
				LEVEL_13_FD = new Mood(12, 46, 0.09F),
				SKYBREAK = new Mood(52, 235, 0.03F),
				DEFAULT = new Mood(9, 44, 0.11F);
		static final Mood ZENITH = new Mood(24, 320, 0.11F);
		static final Mood GAMMA = new Mood(20, 90, 0.03F);

		static Mood of(Identifier dimension) {
			return switch (dev.noclip.backrooms.core.BackroomsDimensions.basePath(dimension)) {
				case "level_0" -> LEVEL_0;
				case "level_0.1" -> ZENITH;
				case "level_3" -> LEVEL_3;
				case "level_4" -> LEVEL_4;
				case "level_5" -> LEVEL_5;
				case "level_6" -> LEVEL_6_MID;
				case "level_7" -> LEVEL_7;
				case "level_9" -> LEVEL_9;
				case "level_10" -> LEVEL_10;
				case "level_11" -> LEVEL_11;
				case "level_12" -> LEVEL_12;
				case "level_13" -> LEVEL_13;
				case "level_13_fd" -> LEVEL_13_FD;
				case "level_skybreak" -> SKYBREAK;
				default -> DEFAULT;
			};
		}
	}

	/** A level's own underwater fog (Level 7's depth bands); registered once at client start. */
	public interface WaterFog {
		void apply(Camera camera, FogData fog, float nightVision);

		/** Lightmap brightness under water at this camera height (sky light dies within 15 blocks of water). */
		default float brightness(double cameraY) {
			return Float.NaN;
		}
	}

	private record LevelWaterFog(String levelPath, WaterFog fog) {
	}

	/** An entity-air/region fog override (e.g. Level 7's orange fog zone); registered once at client start. */
	public interface AirFog {
		void apply(Camera camera, FogData fog, float nightVision);
	}

	private record LevelAirFog(String levelPath, AirFog fog) {
	}

	private static final List<LevelWaterFog> WATER_FOGS = new ArrayList<>();
	private static final List<LevelAirFog> AIR_FOGS = new ArrayList<>();

	public static void registerWaterFog(String levelPath, WaterFog fog) {
		WATER_FOGS.add(new LevelWaterFog(levelPath, fog));
	}

	public static void registerAirFog(String levelPath, AirFog fog) {
		AIR_FOGS.add(new LevelAirFog(levelPath, fog));
	}

	/** A level's full-screen colour pass (Level 9's fog-faded colour): the post effect to run, or null for none. */
	public interface ScreenPass {
		@org.jspecify.annotations.Nullable Identifier effect(Minecraft client);
	}

	private record LevelScreenPass(String levelPath, ScreenPass pass) {
	}

	private static final List<LevelScreenPass> SCREEN_PASSES = new ArrayList<>();

	public static void registerScreenPass(String levelPath, ScreenPass pass) {
		SCREEN_PASSES.add(new LevelScreenPass(levelPath, pass));
	}

	/** With the world drawn (before the hand): the current level's colour pass, if it has one. Colour needs no depth. */
	public static void screenPass(com.mojang.blaze3d.pipeline.RenderTarget target, com.mojang.blaze3d.resource.GraphicsResourceAllocator resources) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || litAuditMode || SCREEN_PASSES.isEmpty()) return;
		String path = dev.noclip.backrooms.core.BackroomsDimensions.basePath(client.level.dimension().identifier());
		for (LevelScreenPass p : SCREEN_PASSES) {
			if (!p.levelPath().equals(path)) continue;
			Identifier id = p.pass().effect(client);
			if (id == null) continue;
			var chain = client.getShaderManager().getPostChain(id, net.minecraft.client.renderer.LevelTargetBundle.MAIN_TARGETS);
			if (chain != null) chain.process(target, resources);
		}
	}

	public static float flashlightStrength() {
		return smoothStrength;
	}

	private static boolean inGamma;
	private static boolean inBoiler5;

	static Mood mood(Minecraft client) {
		Mood mood = Mood.of(client.level.dimension().identifier());
		if (mood == Mood.LEVEL_3 && inGamma) return Mood.GAMMA;
		if (mood == Mood.LEVEL_5 && inBoiler5) return Mood.LEVEL_5_BOILER;
		if (mood == Mood.LEVEL_6_MID && client.player != null) {
			int y = client.player.getBlockY();
			if (y >= 68) return Mood.LEVEL_6_UPPER;
			if (y < 36) return Mood.LEVEL_6_LOWER;
		}
		return mood;
	}

	private Look() {
	}

	public static void register() {
		ResourceLoader.registerBuiltinPack(PACK, FabricLoader.getInstance().getModContainer(BackroomsMod.MOD_ID).orElseThrow(),
				Component.translatable("pack.noclip_backrooms.realistic"), PackActivationType.DEFAULT_ENABLED);
		// Also enable built-in realistic labPBR packs carried by separately downloaded level-pack addon jars.
		for (var mod : FabricLoader.getInstance().getAllMods()) {
			var custom = mod.getMetadata().getCustomValue(dev.noclip.backrooms.core.pack.LevelPacks.CUSTOM_KEY);
			if (custom == null || custom.getType() != net.fabricmc.loader.api.metadata.CustomValue.CvType.OBJECT) continue;
			var obj = custom.getAsObject();
			if (obj.containsKey("realistic") && obj.get("realistic").getAsBoolean()) {
				Identifier packId = Identifier.fromNamespaceAndPath(mod.getMetadata().getId(), "realistic");
				ResourceLoader.registerBuiltinPack(packId, mod, Component.literal(mod.getMetadata().getName() + " (Realistic)"),
						PackActivationType.DEFAULT_ENABLED);
			}
		}
		KeyMapping.Category category = KeyMapping.Category.register(BackroomsMod.id("backrooms"));
		toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.noclip_backrooms.camcorder", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, category));
		dev.noclip.backrooms.core.field.TapeViewfinder.bindDepthKey(category);
		dev.noclip.backrooms.core.field.TapeViewfinder.bindNightKey(category);
		ClientLifecycleEvents.CLIENT_STARTED.register(Look::clock);
		ClientTickEvents.END_CLIENT_TICK.register(Look::tick);
		HudElementRegistry.addLast(BackroomsMod.id("camcorder"), CamcorderOverlay::extract);
		HudElementRegistry.addLast(BackroomsMod.id("flashlight_hud"), FlashlightHud::extract);
	}

	/** Turns the VHS camcorder overlay/filter on or off (F7 toggles this instantaneously). */
	public static void setEnabled(boolean on) {
		enabled = on;
	}

	public static boolean isEnabled() {
		return enabled;
	}

	/** Toggles structural lit-audit mode for automated 1080p *_lit_audit.png captures. */
	public static void setLitAuditMode(boolean on) {
		litAuditMode = on;
	}

	public static boolean isLitAuditMode() {
		return litAuditMode;
	}

	/** Whether the player is viewing a Backrooms dimension from their own camera. */
	public static boolean inBackroomsView(Minecraft client) {
		return client.level != null && client.player != null && client.getCameraEntity() == client.player
				&& dev.noclip.backrooms.core.Home.inBackrooms(client.level.dimension());
	}

	/** Whether the VHS camcorder overlay/filter is active (used by CamcorderOverlay and LookClientTest). */
	public static boolean active(Minecraft client) {
		return enabled && inBackroomsView(client);
	}

	/** True when Iris has an active shader pack loaded (safe reflection with zero compile dependency). */
	public static boolean shadersActive() {
		if (!irisChecked) {
			irisChecked = true;
			try {
				Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				irisApi = apiClass.getMethod("getInstance").invoke(null);
				irisIsShaderInUse = apiClass.getMethod("isShaderPackInUse");
			} catch (Throwable ignored) {
				irisApi = null;
				irisIsShaderInUse = null;
			}
		}
		if (irisApi == null || irisIsShaderInUse == null) return false;
		try {
			return Boolean.TRUE.equals(irisIsShaderInUse.invoke(irisApi));
		} catch (Throwable ignored) {
			return false;
		}
	}

	private static float nightVisionScale(Minecraft client, float partialTick) {
		LocalPlayer player = client.player;
		if (player == null || !player.hasEffect(MobEffects.NIGHT_VISION)) return 0.0F;
		return Mth.clamp(GameRenderer.nightVisionScale(player, partialTick), 0.0F, 1.0F);
	}

	/**
	 * Applies Backrooms dark fog whenever inside a Backrooms level (non-shader mode), regardless of whether the
	 * F7 VHS camcorder filter is on or off so toggling F7 never snaps back to white/washed fog.
	 * When Night Vision is active, smoothly expands fog distances and lifts pitch-black haze so the corridor stays visible.
	 */
	public static void darken(Camera camera, FogData fog) {
		darken(camera, fog, 1.0F);
	}

	public static void darken(Camera camera, FogData fog, float partialTick) {
		Minecraft client = Minecraft.getInstance();
		if (fog == null || !inBackroomsView(client) || shadersActive()) return;
		if (litAuditMode && camera.getFluidInCamera() == FogType.WATER) {
			// Underwater structural audit shots (Level 7): see the seabed and wrecks through clear water.
			fog.environmentalStart = 16.0F;
			fog.environmentalEnd = Math.max(96.0F, fog.renderDistanceEnd * 0.8F);
			return;
		}
		if (camera.getFluidInCamera() == FogType.WATER) {
			String path = dev.noclip.backrooms.core.BackroomsDimensions.basePath(client.level.dimension().identifier());
			for (LevelWaterFog f : WATER_FOGS) {
				if (f.levelPath().equals(path)) f.fog().apply(camera, fog, nightVisionScale(client, partialTick));
			}
			return;
		}
		if (camera.getFluidInCamera() != FogType.NONE) return;
		if (litAuditMode) {
			fog.environmentalStart = Math.max(64.0F, fog.renderDistanceEnd * 0.5F);
			fog.environmentalEnd = Math.max(140.0F, fog.renderDistanceEnd);
			fog.color.set(0.22F, 0.24F, 0.27F, 1.0F);
			return;
		}
		Mood mood = mood(client);
		if (mood == Mood.LEVEL_11) {
			// day and night come from the sky; keep vanilla's fog colour, pull the haze in a little
			fog.environmentalStart = Math.min(fog.environmentalStart, mood.start());
			fog.environmentalEnd = Math.min(fog.environmentalEnd, mood.end());
			return;
		}
		float darkStart = Math.min(fog.environmentalStart, mood.start());
		float darkEnd = Math.min(fog.environmentalEnd, mood.end());
		float r, g, b;
		if (mood == Mood.LEVEL_4) {
			r = 0.80F;
			g = 0.84F;
			b = 0.87F;
		} else if (mood == Mood.LEVEL_5) {
			r = 0.055F;
			g = 0.036F;
			b = 0.018F;
		} else if (mood == Mood.LEVEL_5_BOILER) {
			r = 0.028F;
			g = 0.016F;
			b = 0.010F;
		} else if (mood == Mood.LEVEL_6_UPPER) {
			r = 0.075F;
			g = 0.090F;
			b = 0.120F;
		} else if (mood == Mood.LEVEL_7) {
			// bone-ash haze over a dead calm sea (docs: sick bone grey #8C9599, dimmed by the overcast)
			r = 0.30F;
			g = 0.33F;
			b = 0.34F;
		} else if (mood == Mood.LEVEL_10) {
			// a low grey overcast over the wheat (docs: fog #9A9E9C, a dull day that never ends)
			r = 0.50F;
			g = 0.52F;
			b = 0.51F;
		} else if (mood == Mood.LEVEL_12) {
			// the white goes on until it is the haze (fog #F2F2F0)
			r = 0.95F;
			g = 0.95F;
			b = 0.94F;
		} else if (mood == Mood.LEVEL_6_MID || mood == Mood.LEVEL_6_LOWER) {
			r = 0.008F;
			g = 0.010F;
			b = 0.014F;
		} else {
			r = 0.018F;
			g = 0.016F;
			b = 0.012F;
		}

		float nv = nightVisionScale(client, partialTick);
		if (nv > 0.0F) {
			float clearEnd = Math.max(Math.max(darkEnd, 96.0F), fog.renderDistanceEnd);
			float clearStart = Math.max(Math.max(darkStart, 48.0F), clearEnd * 0.5F);
			fog.environmentalStart = Mth.lerp(nv, darkStart, clearStart);
			fog.environmentalEnd = Mth.lerp(nv, darkEnd, clearEnd);
			boolean keep = mood == Mood.LEVEL_4 || mood == Mood.LEVEL_10 || mood == Mood.LEVEL_12;
			float lr = keep ? r : Math.max(r, 0.14F);
			float lg = keep ? g : Math.max(g, 0.14F);
			float lb = keep ? b : Math.max(b, 0.13F);
			fog.color.set(Mth.lerp(nv, r, lr), Mth.lerp(nv, g, lg), Mth.lerp(nv, b, lb), 1.0F);
		} else {
			fog.environmentalStart = darkStart;
			fog.environmentalEnd = darkEnd;
			fog.color.set(r, g, b, 1.0F);
		}
		String airPath = dev.noclip.backrooms.core.BackroomsDimensions.basePath(client.level.dimension().identifier());
		for (LevelAirFog f : AIR_FOGS) {
			if (f.levelPath().equals(airPath)) f.fog().apply(camera, fog, nv);
		}
	}

	/**
	 * Applies calibrated lightmap falloff whenever inside a Backrooms level without Iris shaders, independent of F7.
	 * Skipped when Iris shaders are active so shader packs control cave lighting without double darkening.
	 * Preserves vanilla Night Vision brightness boost (including last-10s flicker via {@code nightVisionEffectIntensity}).
	 */
	public static void falloff(LightmapRenderState state) {
		Minecraft client = Minecraft.getInstance();
		if (!inBackroomsView(client) || shadersActive()) return;
		if (litAuditMode) {
			state.brightness = Math.max(state.brightness, 0.95F);
			return;
		}
		Camera camera = client.gameRenderer.mainCamera();
		if (camera != null && camera.getFluidInCamera() == FogType.WATER) {
			String path = dev.noclip.backrooms.core.BackroomsDimensions.basePath(client.level.dimension().identifier());
			for (LevelWaterFog f : WATER_FOGS) {
				float b = f.levelPath().equals(path) ? f.fog().brightness(camera.position().y) : Float.NaN;
				if (!Float.isNaN(b)) {
					float nvw = Mth.clamp(state.nightVisionEffectIntensity, 0.0F, 1.0F);
					state.brightness = Mth.lerp(nvw, b, Math.max(state.brightness, 0.90F));
					// sea-green ambient where sky light no longer reaches, fading out with depth
					float k = Math.max(0.0F, b);
					state.ambientColor = new org.joml.Vector3f(1.0F * k, 1.6F * k, 1.8F * k);
					return;
				}
			}
		}
		float dark = -mood(client).falloff();
		float nv = Mth.clamp(state.nightVisionEffectIntensity, 0.0F, 1.0F);
		state.brightness = nv > 0.0F ? Mth.lerp(nv, dark, Math.max(state.brightness, 0.90F)) : dark;
	}

	static int recordingTicks() {
		return recording;
	}

	private static void tick(Minecraft client) {
		// Single-flip consume so a lag spike can never double-toggle F7 back to its old state.
		if (toggle.consumeClick()) {
			while (toggle.consumeClick()) {
				// Drain duplicate queued clicks from the same tick.
			}
			enabled = !enabled;
			if (client.player != null) {
				String key = shadersActive()
						? (enabled ? "message.noclip_backrooms.camcorder_hud_on" : "message.noclip_backrooms.camcorder_hud_off")
						: (enabled ? "message.noclip_backrooms.camcorder_on" : "message.noclip_backrooms.camcorder_off");
				client.player.sendOverlayMessage(Component.translatable(key));
			}
		}

		boolean inBackrooms = inBackroomsView(client);
		boolean shaders = shadersActive();
		inGamma = inBackrooms && dev.noclip.backrooms.level3.Level3.is(client.level)
				&& dev.noclip.backrooms.level3.Level3.insideGamma(client.level, client.player.getBlockX(), client.player.getBlockZ());
		inBoiler5 = inBackrooms && dev.noclip.backrooms.level5.Level5.is(client.level)
				&& dev.noclip.backrooms.level5.Level5.inBoilerRoom(client.level, client.player.getBlockX(), client.player.getBlockZ());
		recording = (enabled && inBackrooms) ? recording + 1 : 0;

		updateFlashlightBeamState(client);

		// Keep our lightweight post-effect mounted once while inside Backrooms without shaders;
		// F7 flips a 1-byte uniform in ClockSampler (0ms instant switch, zero GPU pipeline reload!).
		boolean wantPost = inBackrooms && !shaders;
		Identifier current = client.gameRenderer.currentPostEffect();
		if (wantPost) {
			writeClock(client);
			if (!CAMCORDER.equals(current)) {
				((GameRendererAccess) client.gameRenderer).noclip_backrooms$setPostEffect(CAMCORDER);
			}
		} else if (CAMCORDER.equals(current)) {
			client.gameRenderer.clearPostEffect();
		}
	}

	private static void updateFlashlightBeamState(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null || player.isSpectator() || !player.isAlive()) {
			smoothStrength = Mth.lerp(0.35F, smoothStrength, 0.0F);
			return;
		}
		ItemStack main = player.getMainHandItem();
		ItemStack off = player.getOffhandItem();
		ItemStack litStack = ItemStack.EMPTY;
		InteractionHand hand = null;
		if (FlashlightItem.isLit(main)) {
			litStack = main;
			hand = InteractionHand.MAIN_HAND;
		} else if (FlashlightItem.isLit(off)) {
			litStack = off;
			hand = InteractionHand.OFF_HAND;
		}

		if (litStack.isEmpty()) {
			smoothStrength = Mth.lerp(0.42F, smoothStrength, 0.0F);
			if (smoothStrength < 0.004F) smoothStrength = 0.0F;
			return;
		}

		boolean infinite = FlashlightItem.isInfinite(litStack);
		float targetStrength = infinite ? 1.0F : 0.86F;
		if (!infinite && FlashlightItem.battery(litStack) <= FlashlightItem.SECONDS_PER_BAR / 2 && RANDOM.nextInt(18) == 0) {
			targetStrength *= 0.35F;
		}

		double maxRange = infinite ? 24.0 : 18.0;
		var rule = dev.noclip.backrooms.core.FlashlightRules.evaluate(client.level, player, infinite);
		if (rule != null) {
			maxRange = Math.min(maxRange, rule.maxRange());
			targetStrength *= rule.clientStrengthScale();
		}
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		BlockHitResult hit = client.level.clip(new ClipContext(eye, eye.add(look.scale(maxRange)),
				ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
		double hitDist = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(eye) : maxRange;
		float targetDist = Mth.clamp((float) (hitDist / 24.0), 0.0F, 1.0F);

		// Subtle physical hand-side offset + gentle walking bob
		float sideOffset = (hand == InteractionHand.MAIN_HAND ? 0.022F : -0.022F);
		float speed = (float) player.getDeltaMovement().horizontalDistance();
		float bobX = Mth.sin(player.tickCount * 0.42F) * Math.min(0.014F, speed * 0.055F);
		float bobY = Mth.cos(player.tickCount * 0.84F) * Math.min(0.012F, speed * 0.045F);

		smoothStrength = Mth.lerp(0.45F, smoothStrength, targetStrength);
		smoothInfinite = Mth.lerp(0.35F, smoothInfinite, infinite ? 1.0F : 0.0F);
		smoothCenterX = Mth.lerp(0.38F, smoothCenterX, 0.5F + sideOffset + bobX);
		smoothCenterY = Mth.lerp(0.38F, smoothCenterY, 0.485F + bobY);
		smoothDist = Mth.lerp(0.35F, smoothDist, targetDist);
	}

	private static void clock(Minecraft client) {
		if (clock != null) return;
		clock = new DynamicTexture(() -> "noclip_backrooms camcorder clock", 4, 1, false);
		client.getTextureManager().register(CLOCK, clock);
	}

	/**
	 * 4x1 control texture read by {@code shaders/post/camcorder.fsh}:
	 * <ul>
	 *   <li>Pixel 0: tick hi/lo byte + random grain seed</li>
	 *   <li>Pixel 1: fog start, fog end, lightmap falloff</li>
	 *   <li>Pixel 2: VHS filter toggle (0/255), flashlight beam strength (0..255), flashlight style (0 warm / 255 arc)</li>
	 *   <li>Pixel 3: flashlight center X offset, center Y offset, normalized hit distance</li>
	 * </ul>
	 */
	private static void writeClock(Minecraft client) {
		clock(client);
		ticks = (ticks + 1) & 0xFFFF;
		Mood mood = mood(client);
		int camByte = enabled ? 255 : 0;
		int flStrByte = Mth.clamp(Math.round(smoothStrength * 255.0F), 0, 255);
		int flStyleByte = Mth.clamp(Math.round(smoothInfinite * 255.0F), 0, 255);
		int flCxByte = Mth.clamp(Math.round(((smoothCenterX - 0.5F) / 0.24F + 0.5F) * 255.0F), 0, 255);
		int flCyByte = Mth.clamp(Math.round(((smoothCenterY - 0.5F) / 0.24F + 0.5F) * 255.0F), 0, 255);
		int flDistByte = Mth.clamp(Math.round(smoothDist * 255.0F), 0, 255);

		float effectiveFalloff = litAuditMode ? 0.0F : mood.falloff() * (1.0F - nightVisionScale(client, 1.0F));

		clock.getPixels().setPixel(0, 0, 0xFF000000 | (ticks >> 8) << 16 | (ticks & 0xFF) << 8 | RANDOM.nextInt(256));
		clock.getPixels().setPixel(1, 0, 0xFF000000 | Math.min(mood.start(), 255) << 16 | Math.min(mood.end(), 255) << 8 | Math.round(effectiveFalloff * 255));
		clock.getPixels().setPixel(2, 0, 0xFF000000 | camByte << 16 | flStrByte << 8 | flStyleByte);
		clock.getPixels().setPixel(3, 0, 0xFF000000 | flCxByte << 16 | flCyByte << 8 | flDistByte);
		clock.upload();
	}
}
