package dev.noclip.backrooms.level7;

import dev.noclip.backrooms.core.look.Look;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level 7 B05 deep-sea look (docs/5-樓層/014-Level7-深海恐懼症.md, section 二 3): depth-banded water fog, the bone-fog
 * haze lying on the sea and foam where the still water meets something solid, marine snow, twilight bone chips and
 * bubble strings below, the bone-dust grit at the screen edge (skin deposit), and the light shafts' tint. Without a
 * shader pack everything runs at full strength; with one, the fog is left to the pack and the rest is thinned out.
 * B06: buoyancy, and the pressure tremor and ringing ears below the daylight band.
 */
public final class Level7Client {
	private static final DustParticleOptions BONE_HAZE = new DustParticleOptions(0xB9BFBF, 2.4F);
	private static final DustParticleOptions FOAM = new DustParticleOptions(0xE6ECEA, 0.7F);
	private static final DustParticleOptions BONE_CHIP = new DustParticleOptions(0xE4DFD0, 0.9F);
	private static final int SHAFT_FULL = 0xFFFFFFFF;
	/** Under shaders the pack draws its own light: the shaft is tinted close to the water so it only hints. */
	private static final int SHAFT_SHADERS = 0xFF4E646A;

	/** B07 plunge: ticks the camera tips over the threshold and down at the sea (0.7 s). */
	public static final int FLIP_TICKS = 14;
	private static int flip;
	private static float flipFrom;
	private static int plunges;
	private static float orangeFog;
	private static float mirrorTension;
	private static float mirrorFlash;
	private static final DustParticleOptions MIRROR_TETHER = new DustParticleOptions(0xA6D8E4, 0.85F);

	private Level7Client() {
	}

	private static final net.minecraft.client.model.geom.ModelLayerLocation INFLATABLE_LAYER =
			new net.minecraft.client.model.geom.ModelLayerLocation(Level7.id("boat/l7_inflatable_raft"), "main");
	private static final net.minecraft.client.model.geom.ModelLayerLocation WOODEN_LAYER =
			new net.minecraft.client.model.geom.ModelLayerLocation(Level7.id("boat/l7_wooden_raft"), "main");

	public static void register() {
		// B12 rafts: vanilla boat and raft models; textures at textures/entity/boat/<id>.png
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(INFLATABLE_LAYER,
				net.minecraft.client.model.object.boat.BoatModel::createBoatModel);
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(WOODEN_LAYER,
				net.minecraft.client.model.object.boat.RaftModel::createRaftModel);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Level7Rafts.INFLATABLE,
				c -> new net.minecraft.client.renderer.entity.BoatRenderer(c, INFLATABLE_LAYER));
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Level7Rafts.WOODEN,
				c -> new net.minecraft.client.renderer.entity.RaftRenderer(c, WOODEN_LAYER));
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Level7MirrorReflection.TYPE,
				Level7MirrorReflectionRenderer::new);
		Look.registerWaterFog("level_7", new Look.WaterFog() {
			@Override
			public void apply(net.minecraft.client.Camera camera, net.minecraft.client.renderer.fog.FogData fog, float nightVision) {
				float[] f = Level7Visuals.waterFog(camera.position().y);
				fog.environmentalStart = Mth.lerp(nightVision, f[0], 12.0F);
				fog.environmentalEnd = Mth.lerp(nightVision, f[1], 48.0F);
				fog.color.set(Mth.lerp(nightVision, f[2], 0.10F), Mth.lerp(nightVision, f[3], 0.16F), Mth.lerp(nightVision, f[4], 0.19F), 1.0F);
			}

			@Override
			public float brightness(double cameraY) {
				return Level7Visuals.brightness(cameraY);
			}
		});
		Level7LightShaftBlock.hideWhen(Look::shadersActive);
		BlockColorRegistry.register(List.of(new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return Look.shadersActive() ? SHAFT_SHADERS : SHAFT_FULL;
			}
		}), Level7Blocks.LIGHT_SHAFT);
		// B11 gravity water: the same cold grey-blue as the sea surface (biome water colour)
		BlockColorRegistry.register(List.of(new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return 0xFF3A5C66;
			}
		}), Level7Blocks.GRAVITY_WATER);
		Look.registerAirFog("level_7", Level7Client::applyOrangeAirFog);
		ClientTickEvents.END_CLIENT_TICK.register(Level7Client::tick);
		HudElementRegistry.addFirst(Level7.id("l7_orange_haze"), Level7Client::orangeVeil);
		HudElementRegistry.addFirst(Level7.id("l7_mirror_veil"), Level7Client::mirrorVeil);
		HudElementRegistry.addFirst(Level7.id("l7_depth_dark"), Level7Client::depthDark);
		HudElementRegistry.addLast(Level7.id("l7_skin_deposit"), Level7Client::grit);
	}

	private static void tick(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer player = client.player;
		if (level == null || player == null || !Level7.is(level)) {
			orangeFog = 0.0F;
			mirrorTension = 0.0F;
			mirrorFlash = 0.0F;
			return;
		}
		if (client.isPaused()) return;
		buoy(player);
		plunge(level, player);
		updateOrangeFog(level, player);
		updateMirrorCue(level, player);
		if (Look.isLitAuditMode()) return;
		pressure(level, player);
		if ((player.tickCount & 1) != 0) return;
		RandomSource random = level.getRandom();
		boolean full = !Look.shadersActive();
		double px = player.getX(), py = player.getEyeY(), pz = player.getZ();
		if (player.isUnderWater()) {
			underwater(level, random, full, px, py, pz);
			return;
		}
		if (py < Level7Layout.SURFACE_Y - 2 || py > Level7Layout.SURFACE_Y + 40) return;
		// bone haze: a thin grey layer lying on the water around the player
		for (int i = 0, n = full ? 5 : 2; i < n; i++) {
			double x = px + (random.nextDouble() - 0.5) * 36.0, z = pz + (random.nextDouble() - 0.5) * 36.0;
			level.addParticle(BONE_HAZE, x, Level7Layout.SURFACE_Y + 0.2 + random.nextDouble() * 1.6, z, 0.0, 0.0, 0.0);
		}
		// foam where the still sea laps against posts, ladders, rocks and hulls
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0, n = full ? 14 : 6; i < n; i++) {
			int x = Mth.floor(px) + random.nextInt(25) - 12, z = Mth.floor(pz) + random.nextInt(25) - 12;
			if (!level.getBlockState(pos.set(x, Level7Layout.SEA_TOP, z)).is(Blocks.WATER)) continue;
			if (!touchesSolid(level, pos, x, z)) continue;
			for (int k = 0; k < 2; k++) {
				level.addParticle(FOAM, x + random.nextDouble(), Level7Layout.SURFACE_Y + 0.05, z + random.nextDouble(), 0.0, 0.0, 0.0);
			}
		}
	}

	/** How many times the door plunge has played this session (tests). */
	public static int plunges() {
		return plunges;
	}

	/**
	 * B07 (2A): stepping over the threshold, the view tips forward and down at the sea rushing up for 0.7 s, then a
	 * gasp as you hit the water. The fall itself is harmless (Level7Events resets it).
	 */
	private static void plunge(ClientLevel level, LocalPlayer player) {
		if (flip > 0) {
			flip--;
			float t = Math.min(1.0F, (FLIP_TICKS - flip) / 8.0F);
			float eased = t * t * (3.0F - 2.0F * t);
			player.setXRot(Mth.lerp(eased, flipFrom, 82.0F));
			if (flip == 0 || player.isInWater()) {
				flip = 0;
				level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_HURT_DROWN,
						net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 0.8F, false);
			}
			return;
		}
		if (player.isSpectator() || player.getAbilities().flying || player.onClimbable() || player.isInWater()) return;
		if (player.getDeltaMovement().y < -0.08 && player.getY() < Level7Layout.SLAB_Y + 0.6
				&& Level7Events.inPorchDrop(player.getX(), player.getY(), player.getZ())) {
			flip = FLIP_TICKS;
			flipFrom = player.getXRot();
			plunges++;
			level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_SMALL_FALL,
					net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 0.6F, false);
		}
	}

	/** Strength of Level 38 orange haze currently around the camera (0..1). */
	public static float orangeFogStrength() {
		return orangeFog;
	}

	private static void updateOrangeFog(ClientLevel level, LocalPlayer player) {
		BlockPos eye = BlockPos.containing(player.getEyePosition());
		float target = 0.0F;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = -1; dy <= 2; dy++) {
				for (int dz = -2; dz <= 2; dz++) {
					BlockState s = level.getBlockState(p.set(eye.getX() + dx, eye.getY() + dy, eye.getZ() + dz));
					if (s.is(Level7Blocks.FOG_CORE)) {
						target = 1.0F;
						break;
					}
					if (s.is(Level7Blocks.ORANGE_HAZE)) {
						int d = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
						target = Math.max(target, d <= 1 ? 0.85F : 0.45F);
					}
				}
				if (target >= 1.0F) break;
			}
			if (target >= 1.0F) break;
		}
		orangeFog = Mth.lerp(0.15F, orangeFog, target);
	}

	private static void applyOrangeAirFog(net.minecraft.client.Camera camera,
			net.minecraft.client.renderer.fog.FogData fog, float nightVision) {
		if (orangeFog <= 0.01F) return;
		float mix = orangeFog * (1.0F - 0.6F * nightVision);
		fog.environmentalStart = Mth.lerp(mix, fog.environmentalStart, 2.0F);
		fog.environmentalEnd = Mth.lerp(mix, fog.environmentalEnd, 14.0F);
		fog.color.set(
				Mth.lerp(mix, fog.color.x(), 0.86F),
				Mth.lerp(mix, fog.color.y(), 0.44F),
				Mth.lerp(mix, fog.color.z(), 0.14F),
				1.0F);
	}

	/** B06 ultra-pure water: you rise unless you dive (sneak, or swim nose-down), or hold a ballast weight. */
	private static void buoy(LocalPlayer player) {
		if (!player.isInWater() || player.isSpectator() || player.getAbilities().flying || player.isPassenger()) return;
		boolean diving = player.isShiftKeyDown() || (player.isSwimming() && player.getXRot() > 25.0F);
		var v = player.getDeltaMovement();
		double vy = Level7Survival.buoyancy(v.y, diving, Level7Items.isHoldingBallast(player));
		if (vy != v.y) player.setDeltaMovement(v.x, vy, v.z);
	}

	/** B06 pressure from the twilight band down: a faint tremor of the view, and ringing ears from midnight down. */
	private static void pressure(ClientLevel level, LocalPlayer player) {
		if (!player.isUnderWater() || player.isSpectator()) return;
		int pressure = Level7Survival.pressure(Level7Layout.bandAt(Mth.floor(player.getEyeY())),
				Level7Items.isWearingDivingHelmet(player));
		if (pressure == 0) return;
		if ((player.tickCount & 3) == 0) {
			RandomSource r = level.getRandom();
			float j = 0.06F * pressure;
			player.setYRot(player.getYRot() + (r.nextFloat() - 0.5F) * j);
			player.setXRot(Mth.clamp(player.getXRot() + (r.nextFloat() - 0.5F) * j, -90.0F, 90.0F));
		}
		if (pressure >= 2 && player.tickCount % 90 == 0) {
			level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(), Level7Sounds.PRESSURE_RING,
					net.minecraft.sounds.SoundSource.AMBIENT, 0.30F, 1.0F, false);
		}
	}

	private static boolean touchesSolid(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int z) {
		for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			BlockState s = level.getBlockState(pos.set(x + d[0], Level7Layout.SEA_TOP, z + d[1]));
			if (!s.isAir() && !s.is(Blocks.WATER) && !s.is(Level7Blocks.LIGHT_SHAFT)) return true;
		}
		return false;
	}

	private static void underwater(ClientLevel level, RandomSource random, boolean full, double px, double py, double pz) {
		Level7Layout.Band band = Level7Layout.bandAt(Mth.floor(py));
		// marine snow everywhere below the surface
		for (int i = 0, n = full ? 6 : 3; i < n; i++) {
			level.addParticle(ParticleTypes.WHITE_ASH, px + (random.nextDouble() - 0.5) * 20.0, py + random.nextDouble() * 8.0 - 2.0,
					pz + (random.nextDouble() - 0.5) * 20.0, 0.0, -0.01, 0.0);
		}
		// Wikidot: the twilight band is where the white bone fragments drift
		if (band == Level7Layout.Band.TWILIGHT) {
			for (int i = 0, n = full ? 3 : 1; i < n; i++) {
				level.addParticle(BONE_CHIP, px + (random.nextDouble() - 0.5) * 14.0, py + 3.0 + random.nextDouble() * 4.0,
						pz + (random.nextDouble() - 0.5) * 14.0, 0.0, 0.0, 0.0);
			}
		}
		// bubble strings rising out of the tar floor in the deep
		if ((band == Level7Layout.Band.MIDNIGHT || band == Level7Layout.Band.ABYSS) && random.nextInt(full ? 6 : 12) == 0) {
			double x = px + (random.nextDouble() - 0.5) * 16.0, z = pz + (random.nextDouble() - 0.5) * 16.0;
			int floor = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, Mth.floor(x), Mth.floor(z));
			for (int k = 0; k < 8; k++) {
				level.addParticle(ParticleTypes.BUBBLE, x, floor + k * 0.6, z, 0.0, 0.08, 0.0);
			}
		}
	}

	private static void updateMirrorCue(ClientLevel level, LocalPlayer player) {
		Level7MirrorReflection active = null;
		for (var r : level.getEntitiesOfClass(Level7MirrorReflection.class, player.getBoundingBox().inflate(96))) {
			if (player.getUUID().equals(r.ownerUuid())) {
				active = r;
				break;
			}
		}
		float targetTension = 0.0F;
		if (active != null) {
			int st = active.stage();
			targetTension = switch (st) {
				case Level7MirrorReflection.STAGE_MIMIC -> 0.25F;
				case Level7MirrorReflection.STAGE_DESYNC -> 0.55F;
				case Level7MirrorReflection.STAGE_REACH -> 0.90F;
				case Level7MirrorReflection.STAGE_SHATTER -> 1.0F;
				default -> 0.0F;
			};
			if (st == Level7MirrorReflection.STAGE_SHATTER && active.stageTicks() <= 2) {
				mirrorFlash = 1.0F;
			}
			if (!Look.isLitAuditMode() && st >= Level7MirrorReflection.STAGE_REACH && (player.tickCount & 1) == 0) {
				double topY = active.anchorY();
				double botY = active.getY();
				if (topY > botY + 0.5) {
					double frac = level.getRandom().nextDouble();
					double py = Mth.lerp(frac, botY, topY);
					level.addParticle(MIRROR_TETHER,
							active.getX() + (level.getRandom().nextDouble() - 0.5) * 0.25,
							py,
							active.getZ() + (level.getRandom().nextDouble() - 0.5) * 0.25,
							0.0, 0.04, 0.0);
				}
			}
			if (!Look.isLitAuditMode() && st >= Level7MirrorReflection.STAGE_DESYNC && (player.tickCount & 3) == 0) {
				var toR = active.position().subtract(player.getEyePosition()).normalize();
				if (player.getLookAngle().normalize().dot(toR) > 0.72) {
					float j = st >= Level7MirrorReflection.STAGE_REACH ? 0.14F : 0.06F;
					player.setYRot(player.getYRot() + (level.getRandom().nextFloat() - 0.5F) * j);
					player.setXRot(Mth.clamp(player.getXRot() + (level.getRandom().nextFloat() - 0.5F) * j, -90.0F, 90.0F));
				}
			}
		}
		mirrorTension = Mth.lerp(0.15F, mirrorTension, targetTension);
		mirrorFlash = Math.max(0.0F, mirrorFlash - 0.08F);
	}

	private static void mirrorVeil(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || !Level7.is(client.level) || Look.isLitAuditMode()) return;
		if (mirrorTension <= 0.02F && mirrorFlash <= 0.01F) return;
		int w = graphics.guiWidth(), h = graphics.guiHeight();
		if (mirrorTension > 0.02F) {
			int edgeAlpha = Mth.clamp(Math.round(mirrorTension * 0.28F * 255.0F), 0, 90);
			int bw = Math.max(8, w / 16), bh = Math.max(8, h / 14);
			int col = (edgeAlpha << 24) | 0x8CB8C8;
			graphics.fill(0, 0, w, bh, col);
			graphics.fill(0, h - bh, w, h, col);
			graphics.fill(0, bh, bw, h - bh, col);
			graphics.fill(w - bw, bh, w, h - bh, col);
		}
		if (mirrorFlash > 0.01F) {
			int flashAlpha = Mth.clamp(Math.round(mirrorFlash * 0.45F * 255.0F), 0, 140);
			graphics.fill(0, 0, w, h, (flashAlpha << 24) | 0xDFF4FA);
		}
	}

	private static void orangeVeil(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || !Level7.is(client.level) || Look.isLitAuditMode() || orangeFog <= 0.01F) return;
		var camera = client.gameRenderer.mainCamera();
		if (camera != null && camera.getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) return;
		float maxAlpha = Look.shadersActive() ? 0.42F : 0.18F;
		int alpha = Mth.clamp(Math.round(orangeFog * maxAlpha * 255.0F), 0, 255);
		if (alpha > 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (alpha << 24) | 0xD86A22);
	}

	/**
	 * Under a shader pack the pack's own water fog is the same at every depth, so the bands get their darkness from a
	 * screen shade instead. Holding a lit flashlight softens the center veil into a peripheral vignette so beams stay clear.
	 */
	private static void depthDark(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || !Level7.is(client.level) || !Look.shadersActive() || Look.isLitAuditMode()) return;
		var camera = client.gameRenderer.mainCamera();
		if (camera == null || camera.getFluidInCamera() != net.minecraft.world.level.material.FogType.WATER) return;
		float fl = Look.flashlightStrength();
		float base = Level7Visuals.shaderShade(camera.position().y, fl);
		int w = graphics.guiWidth(), h = graphics.guiHeight();
		if (fl <= 0.05F) {
			int alpha = Mth.clamp(Math.round(base * 255.0F), 0, 217);
			if (alpha > 0) graphics.fill(0, 0, w, h, (alpha << 24) | 0x010304);
			return;
		}
		int centerAlpha = Mth.clamp(Math.round(base * 0.45F * 255.0F), 0, 217);
		int outerAlpha = Mth.clamp(Math.round(base * 1.15F * 255.0F), 0, 217);
		int bands = 5;
		int prevX0 = 0, prevY0 = 0, prevX1 = w, prevY1 = h;
		for (int i = 0; i < bands; i++) {
			float t = (float) i / bands;
			int a = Math.round(Mth.lerp(t, outerAlpha, centerAlpha));
			int x0 = w * (i + 1) / (bands * 3);
			int y0 = h * (i + 1) / (bands * 3);
			int x1 = w - x0, y1 = h - y0;
			int col = (a << 24) | 0x010304;
			if (a > 0) {
				graphics.fill(prevX0, prevY0, prevX1, y0, col);
				graphics.fill(prevX0, y1, prevX1, prevY1, col);
				graphics.fill(prevX0, y0, x0, y1, col);
				graphics.fill(x1, y0, prevX1, y1, col);
			}
			prevX0 = x0;
			prevY0 = y0;
			prevX1 = x1;
			prevY1 = y1;
		}
		if (centerAlpha > 0) graphics.fill(prevX0, prevY0, prevX1, prevY1, (centerAlpha << 24) | 0x010304);
	}

	/** The bone dust settling on skin: grey grit gathering at the screen edges, heavier as the deposit grows. */
	private static void grit(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || client.level == null || !Level7.is(client.level) || client.gui.hud.isHidden()) return;
		int deposit = Level7Events.deposit(player);
		if (deposit <= 0) return;
		int w = graphics.guiWidth(), h = graphics.guiHeight();
		int count = deposit * 9;
		int alpha = 70 + deposit * 120 / Level7SkinDeposit.MAX;
		long seed = 0x7B07L;
		for (int i = 0; i < count; i++) {
			seed = seed * 6364136223846793005L + 1442695040888963407L;
			int x = (int) ((seed >>> 33) % w);
			seed = seed * 6364136223846793005L + 1442695040888963407L;
			int y = (int) ((seed >>> 33) % h);
			int edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
			// grit hugs the border: fewer grains the farther in, nothing past a fifth of the screen
			if (edge > Math.min(w, h) / 5 || ((seed >>> 20) & 63) < edge * 64 / Math.max(1, Math.min(w, h) / 5)) continue;
			int size = 1 + (int) ((seed >>> 40) & 1);
			int grey = 0xB8 + (int) ((seed >>> 44) & 0x1F);
			graphics.fill(x, y, x + size, y + size, (alpha << 24) | (grey << 16) | ((grey - 4) << 8) | (grey - 10));
		}
	}
}
