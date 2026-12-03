package dev.noclip.backrooms.monsters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import dev.noclip.backrooms.monsters.shadowsecretary.ShadowSecretary;
import org.junit.jupiter.api.Test;

final class ShadowSecretaryAssetsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/noclip_backrooms");
	private static final Path DATA = Path.of("src/main/resources/data/noclip_backrooms");

	@Test
	void binarySkinnedMeshAndAnimationClipsAreValid() throws IOException {
		Path meshPath = ASSETS.resolve("monsters/shadow_secretary_mesh.bin");
		assertTrue(Files.isRegularFile(meshPath), "Missing shadow_secretary_mesh.bin");

		int boneCount;
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(meshPath)))) {
			byte[] magic = new byte[4];
			in.readFully(magic);
			assertEquals("SSKM", new String(magic, StandardCharsets.US_ASCII));
			assertEquals(1, in.readInt());

			boneCount = in.readInt();
			assertEquals(21, boneCount, "Expected 21 deform bones");
			for (int b = 0; b < boneCount; b++) {
				int len = in.readUnsignedShort();
				byte[] nb = new byte[len];
				in.readFully(nb);
				String name = new String(nb, StandardCharsets.UTF_8);
				assertTrue(!name.isEmpty());
				in.readFloat();
				in.readFloat();
				in.readFloat();
			}

			int vertCount = in.readInt();
			assertTrue(vertCount > 5000 && vertCount < 65535, "Unexpected vertCount: " + vertCount);

			float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
			for (int i = 0; i < vertCount; i++) {
				in.readFloat();
				float py = in.readFloat();
				in.readFloat();
				minY = Math.min(minY, py);
				maxY = Math.max(maxY, py);
				in.readFloat(); in.readFloat(); in.readFloat();
				float u = in.readFloat(), v = in.readFloat();
				assertTrue(u >= -0.01F && u <= 1.01F && v >= -0.01F && v <= 1.01F);
				int b0 = in.readUnsignedByte(), b1 = in.readUnsignedByte(),
					b2 = in.readUnsignedByte(), b3 = in.readUnsignedByte();
				assertTrue(b0 < boneCount && b1 < boneCount && b2 < boneCount && b3 < boneCount);
				float wSum = in.readFloat() + in.readFloat() + in.readFloat() + in.readFloat();
				assertEquals(1.0F, wSum, 0.005F, "Vertex weights must sum to 1.0");
			}
			// Calibrated to 3 blocks tall (0.00m .. 3.00m)
			assertEquals(0.0F, minY, 0.02F, "Bare feet should touch Y=0");
			assertEquals(3.0F, maxY, 0.03F, "Crown height should be 3.0m (3 blocks)");

			int bodyIdxCount = in.readInt();
			assertTrue(bodyIdxCount >= 30000 && bodyIdxCount % 3 == 0);
			for (int i = 0; i < bodyIdxCount; i++) {
				int idx = in.readUnsignedShort();
				assertTrue(idx < vertCount);
			}

			int eyeIdxCount = in.readInt();
			assertTrue(eyeIdxCount >= 60 && eyeIdxCount % 3 == 0);
			for (int i = 0; i < eyeIdxCount; i++) {
				int idx = in.readUnsignedShort();
				assertTrue(idx < vertCount);
			}
		}

		Path animPath = ASSETS.resolve("monsters/shadow_secretary_anims.json");
		assertTrue(Files.isRegularFile(animPath), "Missing shadow_secretary_anims.json");
		JsonObject animRoot = JsonParser.parseString(Files.readString(animPath, StandardCharsets.UTF_8)).getAsJsonObject();
		assertEquals(boneCount, animRoot.getAsJsonArray("bones").size());
		JsonObject clips = animRoot.getAsJsonObject("clips");
		for (String clipName : List.of(
				"idle_observe",
				"curious_lean",
				"gentle_wave",
				"crouch_inspect",
				"walk_graceful",
				"duck_doorway",
				"duck_walk_loop",
				"pickup_lift",
				"pickup_hold",
				"head_pat",
				"cheek_touch",
				"gift_offer",
				"back_hug",
				"pickup_hold_pat",
				"carry_walk")) {
			assertTrue(clips.has(clipName), "Missing animation clip: " + clipName
					+ " (a re-export from the .blend drops the affection clips; rebuild them with: blender -b"
					+ " art/monsters/shadow_secretary/shadow_secretary.blend --python tools/shadow_secretary_clips.py -- affection)");
			JsonObject clip = clips.getAsJsonObject(clipName);
			JsonArray frames = clip.getAsJsonArray("frames");
			assertTrue(frames.size() >= 8, "Too few sampled frames in " + clipName);
			for (JsonElement fe : frames) {
				JsonObject fo = fe.getAsJsonObject();
				assertEquals(boneCount, fo.getAsJsonArray("h").size());
				assertEquals(boneCount, fo.getAsJsonArray("q").size());
			}
		}
	}

	@Test
	void texturesSpawnEggLootAndTranslationsExist() throws IOException {
		for (String rel : List.of(
				"textures/entity/shadow_secretary.png",
				"textures/entity/shadow_secretary_glow.png",
				"textures/item/monsters/shadow_secretary_spawn_egg.png",
				"models/item/monsters/shadow_secretary_spawn_egg.json",
				"items/shadow_secretary_spawn_egg.json")) {
			Path p = ASSETS.resolve(rel);
			assertTrue(Files.isRegularFile(p) && Files.size(p) > 0, "Missing asset: " + rel);
		}

		Path loot = DATA.resolve("loot_table/entities/shadow_secretary.json");
		assertTrue(Files.isRegularFile(loot), "Missing shadow_secretary loot table");
		JsonObject lootObj = JsonParser.parseString(Files.readString(loot, StandardCharsets.UTF_8)).getAsJsonObject();
		assertNotNull(lootObj.getAsJsonArray("pools"));

		for (String langFile : List.of("lang/zh_tw.json", "lang/en_us.json")) {
			JsonObject lang = JsonParser.parseString(Files.readString(ASSETS.resolve(langFile), StandardCharsets.UTF_8)).getAsJsonObject();
			assertTrue(lang.has("entity.noclip_backrooms.shadow_secretary"), "Missing entity name in " + langFile);
			assertTrue(lang.has("item.noclip_backrooms.shadow_secretary_spawn_egg"), "Missing spawn egg name in " + langFile);
			for (String msg : List.of("pickup", "comfort", "pat", "cheek", "hug", "gift_offer", "gift_given")) {
				assertTrue(lang.has("message.noclip_backrooms.shadow_secretary." + msg), "Missing message " + msg + " in " + langFile);
			}
		}
	}

	@Test
	void affectionClipsArePosedForTheDistancesTheGameUses() throws IOException {
		// The clips reach for a player standing exactly this far away; the server slides her to the same spot.
		String tool = Files.readString(Path.of("tools/shadow_secretary_affection.py"), StandardCharsets.UTF_8);
		assertEquals(ShadowSecretary.PAT_DISTANCE, toolValue(tool, "PAT_D"), 1.0E-9);
		assertEquals(ShadowSecretary.CHEEK_DISTANCE, toolValue(tool, "CHEEK_D"), 1.0E-9);
		assertEquals(ShadowSecretary.HUG_DISTANCE, toolValue(tool, "HUG_D"), 1.0E-9);
	}

	private static double toolValue(String source, String name) {
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^" + name + " = ([0-9.]+)$").matcher(source);
		assertTrue(m.find(), "Missing " + name + " in tools/shadow_secretary_affection.py");
		return Double.parseDouble(m.group(1));
	}
}
