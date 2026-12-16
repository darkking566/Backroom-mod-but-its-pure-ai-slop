package dev.noclip.backrooms.level11;

import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.Person;
import dev.noclip.backrooms.level11.Level11Bases.Base;
import dev.noclip.backrooms.level11.Level11Bases.Frame;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;

/**
 * W11, W13 and W14's crowds (附件〈場景對照〉: 人潮用 NPC，人數不比): passers-by standing about the capital's market street and
 * New Times Square while a player is near, cleared again once nobody is. Called once a second from {@link Level11Camp}.
 */
final class Level11Crowd {
	static final String TAG = "noclip_backrooms_l11_crowd_";
	static final int NEAR = 80, GONE = 128;
	private static final List<String> LOOKS = List.of("colonist", "trader", "drifter", "wanderer", "girl", "official", "mason",
			"technician", "tom", "aiko", "elder", "cultivator");

	/** One crowd: where it stands ({x0, z0, x1, z1}), how many, and the floor's y under their feet. */
	record Place(String id, int[] box, int count, int floor) {
	}

	private Level11Crowd() {
	}

	static List<Place> places(long seed) {
		Level11Scenes.Scene w11 = Level11Scenes.standard("W11");
		Level11Layout.Cell c = Level11Layout.cell(seed, w11.i(), w11.j());
		Frame f = Level11Bases.frame(seed, Base.BNTG);
		int yd = Level11Bases.yard(f);
		Level11Layout.Building sb = Level11Bases.building(seed, Base.BNTG, f);
		int sx = (sb.x0() + sb.x1()) / 2;
		int ax = f.x(3, 2), az = f.z(3, 2), bx = f.x(f.w() - 4, yd - 2), bz = f.z(f.w() - 4, yd - 2);
		// W13: on the walkway ahead of the camera, up to the bend
		int[] g = Level11Scenes.w13(Level11Scenes.box(Level11Scenes.standard("W13")));
		return List.of(new Place("w11", new int[] {c.x0() + 4, c.z0() + 26, c.x1() - 4, c.z0() + 30}, 24, Level11Layout.GROUND),
				new Place("w13", new int[] {g[0] - 4, g[2] - 8, g[0] + 2, g[1] - 9}, 22, g[4]),
				new Place("w14", new int[] {Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz)}, 18, Level11Layout.GROUND),
				// and packed in front of the sign wall, between it and where W14 is shot from (9.5 out)
				new Place("w14_front", new int[] {sx - 12, sb.z0() - 7, sx + 12, sb.z0() - 2}, 22, Level11Layout.GROUND));
	}

	static void tick(ServerLevel level, long seed) {
		for (Place p : places(seed)) {
			int[] b = p.box();
			BlockPos mid = new BlockPos((b[0] + b[2]) / 2, p.floor() + 1, (b[1] + b[3]) / 2);
			AABB area = new AABB(b[0], p.floor(), b[1], b[2] + 1, p.floor() + 4, b[3] + 1);
			List<Person> here = level.getEntitiesOfClass(Person.class, area.inflate(8), e -> e.entityTags().contains(TAG + p.id()));
			boolean near = level.players().stream().anyMatch(pl -> pl.blockPosition().closerThan(mid, NEAR));
			if (!near) {
				if (level.players().stream().noneMatch(pl -> pl.blockPosition().closerThan(mid, GONE))) here.forEach(Person::discard);
				continue;
			}
			if (!level.isPositionEntityTicking(mid)) continue;
			RandomSource r = level.getRandom();
			for (int k = here.size(), tries = 0; k < p.count() && tries < p.count() * 4; tries++) {
				BlockPos at = new BlockPos(b[0] + r.nextInt(b[2] - b[0] + 1), p.floor() + 1, b[1] + r.nextInt(b[3] - b[1] + 1));
				if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir() || level.getBlockState(at.below()).isAir()) continue;
				Person person = People.type(LOOKS.get(r.nextInt(LOOKS.size()))).create(level, EntitySpawnReason.EVENT);
				if (person == null) continue;
				float yaw = r.nextFloat() * 360f;
				person.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
				person.setNoAi(true);
				person.setInvulnerable(true);
				person.setPersistenceRequired();
				level.addFreshEntity(person);
				// tags after it is in the world (tagged first, the load cleanup removes it)
				person.setYHeadRot(yaw);
				person.setYBodyRot(yaw);
				person.addTag(TAG + p.id());
				k++;
			}
		}
	}
}
