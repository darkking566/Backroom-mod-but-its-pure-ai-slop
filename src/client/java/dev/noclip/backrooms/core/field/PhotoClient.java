package dev.noclip.backrooms.core.field;

import com.mojang.blaze3d.platform.NativeImage;
import dev.noclip.backrooms.BackroomsMod;
import dev.noclip.backrooms.core.look.Look;
import dev.noclip.backrooms.core.rpg.PlayerRpg;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Util;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The camera's client side: takes the picture (the HUD is put away for the shutter, so only the world is in it), and
 * keeps the textures of the pictures being looked at. A fresh photo develops on the photographer's hands for a while:
 * milky first, then the place, and last, sometimes, someone standing in it who was not there (more often the further
 * gone the photographer's mind is; only in the Backrooms).
 */
public final class PhotoClient {
	/** Ticks with the HUD away before the screen is read, so that a frame without it has been drawn. */
	private static final int SHUTTER_TICKS = 3;
	private static final Deque<UUID> SHOTS = new ArrayDeque<>();
	private static int waiting;
	private static boolean hidHud;
	private static final Map<UUID, Identifier> TEXTURES = new HashMap<>();
	/** How long a fresh photo takes to come out, in milliseconds. */
	public static final long DEVELOP_MS = 15_000;
	/** Photos this client took and is still developing: when the shutter went. */
	private static final Map<UUID, Long> DEVELOPING = new HashMap<>();
	/** The picture as it was without the figure, for photos that have one, while they develop. */
	private static final Map<UUID, byte[]> CLEAN = new HashMap<>();
	private static final Map<UUID, Identifier> CLEAN_TEXTURES = new HashMap<>();
	/** For tests: the next photo has a figure in it if there is room for one. */
	public static boolean forceGhost;

	private PhotoClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(PhotoPayloads.Capture.TYPE, (payload, context) -> {
			Minecraft client = context.client();
			if (SHOTS.isEmpty()) {
				waiting = SHUTTER_TICKS;
				// Only put back what was put away here: someone with the HUD off already keeps it off.
				hidHud = !client.gui.hud.isHidden();
				if (hidHud) client.gui.hud.toggle();
			}
			SHOTS.add(payload.photo());
		});
		ClientPlayNetworking.registerGlobalReceiver(PhotoPayloads.Image.TYPE,
				(payload, context) -> keep(payload.photo(), payload.pixels()));
		ClientPlayNetworking.registerGlobalReceiver(PhotoPayloads.View.TYPE,
				(payload, context) -> {
			PhotoScreen screen = new PhotoScreen(payload.album(), payload.photos());
			if (context.client().gui.screen() instanceof PhotoScreen before) screen.openAt(before);
			context.client().gui.setScreen(screen);
		});
		ClientTickEvents.END_CLIENT_TICK.register(PhotoClient::tick);
		Viewfinder.register();
		Tape.register();
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			shutterDone(client);
			forgetAll(client);
			DEVELOPING.clear();
			CLEAN.clear();
			Viewfinder.reset();
		});
	}

	private static void tick(Minecraft client) {
		long now = Util.getMillis();
		DEVELOPING.entrySet().removeIf(e -> {
			if (now - e.getValue() < DEVELOP_MS) return false;
			CLEAN.remove(e.getKey());
			Identifier clean = CLEAN_TEXTURES.remove(e.getKey());
			if (clean != null) client.getTextureManager().release(clean);
			return true;
		});
		if (SHOTS.isEmpty() || --waiting > 0) return;
		UUID id = SHOTS.peek();
		shutterDone(client);
		float exposure = Viewfinder.exposure();
		// Measured now, with the camera still as it was for the frame being read.
		Frame frame = frame(client);
		PhotoImage.Depth depth = measure(client, frame);
		PhotoImage.Ghost ghost = ghost(client, frame, depth, new Random(id.getMostSignificantBits()));
		Viewfinder.captured();
		DEVELOPING.put(id, Util.getMillis());
		boolean mono = PhotoImage.monochrome(client.level), blank = PhotoImage.blank(client.level);
		Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), screen -> {
			try (screen) {
				long seed = id.getLeastSignificantBits();
				byte[] pixels = blank ? PhotoImage.snow(seed) : PhotoImage.develop(screen::getPixel, screen.getWidth(), screen.getHeight(), seed, exposure, depth, ghost);
				if (ghost != null && !blank) CLEAN.put(id, PhotoImage.develop(screen::getPixel, screen.getWidth(), screen.getHeight(), seed, exposure, depth));
				if (mono) {
					PhotoImage.grey(pixels);
					if (CLEAN.containsKey(id)) PhotoImage.grey(CLEAN.get(id));
				}
				if (ClientPlayNetworking.canSend(PhotoPayloads.Upload.TYPE)) ClientPlayNetworking.send(new PhotoPayloads.Upload(id, pixels));
			}
		});
	}

	private static final int RAYS_X = 162, RAYS_Y = 108;
	private static final double FLASH_REACH = 32;

	/** Where the camera is and which way the photo's frame looks; tanX, tanY: half its width and height one block ahead. */
	private record Frame(Vec3 eye, Vec3 forward, Vec3 up, Vec3 right, double tanX, double tanY) {
		/** Where {@code at} comes out in the frame, (u, v) from the top left, or null behind the camera. */
		double[] project(Vec3 at) {
			Vec3 rel = at.subtract(eye);
			double z = rel.dot(forward);
			if (z < 0.5) return null;
			return new double[] {(rel.dot(right) / (z * tanX) + 1) / 2, (1 - rel.dot(up) / (z * tanY)) / 2};
		}
	}

	private static Frame frame(Minecraft client) {
		Camera camera = client.gameRenderer.mainCamera();
		int width = client.gameRenderer.mainRenderTarget().width, height = client.gameRenderer.mainRenderTarget().height;
		// Half the frame's height and width one block ahead: the screen's, cut down to the 3:2 crop.
		double tan = Math.tan(Math.toRadians(camera.getFov()) / 2);
		return new Frame(camera.position(), new Vec3(camera.forwardVector()), new Vec3(camera.upVector()), new Vec3(camera.leftVector()).scale(-1),
				tan * Math.min(width, height * 3 / 2) / height, tan * Math.min(height, width * 2 / 3) / height);
	}

	/** The flash's range finding: a grid of rays through the frame, read back smoothly between them. */
	private static PhotoImage.Depth measure(Minecraft client, Frame frame) {
		Vec3 eye = frame.eye(), forward = frame.forward(), up = frame.up(), right = frame.right();
		double tanX = frame.tanX(), tanY = frame.tanY();
		int width = client.gameRenderer.mainRenderTarget().width, height = client.gameRenderer.mainRenderTarget().height;
		List<Entity> things = client.level.getEntities(client.player, client.player.getBoundingBox().inflate(FLASH_REACH), e -> !e.isInvisible());
		// The camcorder filter is a wide lens (camcorder.fsh): the rays have to bend as the picture does.
		boolean lens = Look.active(client) && !Look.shadersActive();
		double spanX = (double) Math.min(width, height * 3 / 2) / width, spanY = (double) Math.min(height, width * 2 / 3) / height;
		float[] far = new float[RAYS_X * RAYS_Y];
		for (int j = 0; j < RAYS_Y; j++) {
			for (int i = 0; i < RAYS_X; i++) {
				double x = (i + 0.5) / RAYS_X * 2 - 1, y = 1 - (j + 0.5) / RAYS_Y * 2;
				double cx = x * spanX / 2, cy = y * spanY / 2;
				double bend = lens ? 0.95 + 0.12 * (cx * cx + cy * cy) : 1;
				Vec3 ray = forward.add(right.scale(x * tanX * bend)).add(up.scale(y * tanY * bend)).normalize();
				Vec3 end = eye.add(ray.scale(FLASH_REACH));
				HitResult hit = client.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, client.player));
				double nearest = hit.getType() == HitResult.Type.MISS ? FLASH_REACH : hit.getLocation().distanceTo(eye);
				for (Entity thing : things) {
					// A soft oval rather than the hitbox, whose corners would show as a lit rectangle around a creature.
					Vec3 middle = thing.getBoundingBox().getCenter();
					double along = middle.subtract(eye).dot(ray);
					if (along <= 0 || along >= nearest) continue;
					Vec3 off = eye.add(ray.scale(along)).subtract(middle);
					double r = Math.hypot(Math.hypot(off.x, off.z) / (thing.getBbWidth() / 2), off.y / (thing.getBbHeight() / 2));
					nearest = Mth.lerp(Mth.clamp((1.0 - r) / 0.5, 0, 1), nearest, along);
				}
				far[j * RAYS_X + i] = (float) nearest;
			}
		}
		return (u, v) -> {
			double x = Math.max(0, Math.min(RAYS_X - 1, u * RAYS_X - 0.5)), y = Math.max(0, Math.min(RAYS_Y - 1, v * RAYS_Y - 0.5));
			int i = (int) x, j = (int) y, i1 = Math.min(RAYS_X - 1, i + 1), j1 = Math.min(RAYS_Y - 1, j + 1);
			double top = Mth.lerp(x - i, far[j * RAYS_X + i], far[j * RAYS_X + i1]);
			double bottom = Mth.lerp(x - i, far[j1 * RAYS_X + i], far[j1 * RAYS_X + i1]);
			return Mth.lerp(y - j, top, bottom);
		};
	}

	/** The odds of a figure in a photo taken in the Backrooms: rare with a steady mind, common with a broken one. */
	static double ghostChance(float sanity) {
		double gone = 1 - Math.max(0, Math.min(1, sanity));
		return 0.04 + 0.26 * gone * gone;
	}

	/** Someone standing on the floor a few blocks out in the frame, where the photo can see them; or nobody. */
	private static PhotoImage.Ghost ghost(Minecraft client, Frame frame, PhotoImage.Depth depth, Random random) {
		boolean forced = forceGhost;
		forceGhost = false;
		if (!forced && !(Look.inBackroomsView(client) && random.nextDouble() < ghostChance(PlayerRpg.get(client.player).sanityRatio()))) return null;
		Vec3 eye = frame.eye();
		for (int attempt = 0; attempt < 8; attempt++) {
			Vec3 way = frame.forward().add(frame.right().scale((random.nextDouble() * 2 - 1) * 0.75 * frame.tanX()));
			way = new Vec3(way.x, 0, way.z);
			if (way.lengthSqr() < 1e-4) continue;
			way = way.normalize();
			// Not through a wall: short of the first one that way.
			double out = 6 + random.nextDouble() * 14;
			HitResult wall = clip(client, eye, eye.add(way.scale(out + 1.2)));
			if (wall.getType() != HitResult.Type.MISS) out = wall.getLocation().distanceTo(eye) - 1.2;
			if (out < 5) continue;
			Vec3 above = eye.add(way.scale(out));
			HitResult floor = clip(client, above, above.subtract(0, 6, 0));
			if (floor.getType() == HitResult.Type.MISS) continue;
			Vec3 feet = floor.getLocation();
			if (clip(client, feet.add(0, 0.1, 0), feet.add(0, 2, 0)).getType() != HitResult.Type.MISS) continue;
			double[] low = frame.project(feet), high = frame.project(feet.add(0, 1.95, 0));
			if (low == null || high == null || low[0] < 0.06 || low[0] > 0.94 || high[1] > 0.85) continue;
			double distance = feet.add(0, 1, 0).distanceTo(eye);
			// Something nearer in front of most of them: try elsewhere rather than waste it.
			if (depth.blocks(low[0], (low[1] + high[1]) / 2) < distance - 0.3) continue;
			return PhotoImage.figure(low[0], high[1], low[1], distance, depth);
		}
		return null;
	}

	private static HitResult clip(Minecraft client, Vec3 from, Vec3 to) {
		return client.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
	}

	/** How far a photo this client took has come out, 0..1; 1 for any other. */
	public static float developed(UUID photo) {
		Long since = DEVELOPING.get(photo);
		return since == null ? 1 : Math.min(1, (Util.getMillis() - since) / (float) DEVELOP_MS);
	}

	/** For a photo still developing that has a figure in it: the picture without the figure, else null. */
	public static Identifier cleanTexture(UUID photo) {
		Identifier have = CLEAN_TEXTURES.get(photo);
		if (have != null) return have;
		byte[] pixels = CLEAN.get(photo);
		if (pixels == null) return null;
		Identifier name = upload("photo_clean/" + photo, pixels);
		CLEAN_TEXTURES.put(photo, name);
		return name;
	}

	/** For tests: whether a figure came out on this photo (known while it develops). */
	public static boolean hasGhost(UUID photo) {
		return CLEAN.containsKey(photo);
	}

	/** The shutter closes: the HUD comes back. Shots asked for meanwhile are of the same moment and are let go. */
	private static void shutterDone(Minecraft client) {
		if (hidHud && client.gui.hud.isHidden()) client.gui.hud.toggle();
		hidHud = false;
		SHOTS.clear();
	}

	/** The texture of a photo's picture, or null until it has come (ask once with {@link #request}). */
	public static Identifier texture(UUID photo) {
		return TEXTURES.get(photo);
	}

	private static @org.jspecify.annotations.Nullable Identifier testCard;

	/** The grey test card a photo from a blank level shows anywhere else (PhotoImage.testCard). */
	public static Identifier testCard() {
		if (testCard == null) testCard = upload("photo/test_card", PhotoImage.bars());
		return testCard;
	}

	public static void request(UUID photo) {
		if (!TEXTURES.containsKey(photo)) ClientPlayNetworking.send(new PhotoPayloads.Request(photo));
	}

	private static void keep(UUID photo, byte[] pixels) {
		if (pixels.length != PhotoImage.BYTES || TEXTURES.containsKey(photo)) return;
		TEXTURES.put(photo, upload("photo/" + photo, pixels));
	}

	private static Identifier upload(String path, byte[] pixels) {
		NativeImage image = new NativeImage(PhotoImage.WIDTH, PhotoImage.HEIGHT, false);
		for (int y = 0; y < PhotoImage.HEIGHT; y++) {
			for (int x = 0; x < PhotoImage.WIDTH; x++) image.setPixel(x, y, PhotoImage.argb(pixels, x, y));
		}
		Identifier name = BackroomsMod.id(path);
		DynamicTexture texture = new DynamicTexture(name::toString, image);
		Minecraft.getInstance().getTextureManager().register(name, texture);
		return name;
	}

	/** Lets the textures go (the viewer closed, or the world was left). */
	static void forgetAll(Minecraft client) {
		TEXTURES.values().forEach(client.getTextureManager()::release);
		TEXTURES.clear();
		CLEAN_TEXTURES.values().forEach(client.getTextureManager()::release);
		CLEAN_TEXTURES.clear();
	}
}
