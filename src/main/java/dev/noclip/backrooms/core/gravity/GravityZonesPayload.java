package dev.noclip.backrooms.core.gravity;

import dev.noclip.backrooms.BackroomsMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.AABB;

/** The listed gravity zones of the player's level, and which field and seed it computes the rest from (GravityZones). */
public record GravityZonesPayload(boolean zoned, List<GravityZones.Zone> zones, String field, long seed) implements CustomPacketPayload {
	public static final Type<GravityZonesPayload> TYPE = new Type<>(BackroomsMod.id("gravity_zones"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GravityZonesPayload> STREAM_CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeBoolean(p.zoned());
				buf.writeVarInt(p.zones().size());
				for (GravityZones.Zone z : p.zones()) {
					buf.writeVarInt(z.id());
					AABB b = z.box();
					buf.writeDouble(b.minX);
					buf.writeDouble(b.minY);
					buf.writeDouble(b.minZ);
					buf.writeDouble(b.maxX);
					buf.writeDouble(b.maxY);
					buf.writeDouble(b.maxZ);
					Direction.STREAM_CODEC.encode(buf, z.direction());
					buf.writeFloat(z.strength());
					buf.writeBoolean(z.flippable());
				}
				buf.writeUtf(p.field());
				buf.writeLong(p.seed());
			},
			buf -> {
				boolean zoned = buf.readBoolean();
				int n = buf.readVarInt();
				List<GravityZones.Zone> zones = new ArrayList<>(n);
				for (int i = 0; i < n; i++) {
					int id = buf.readVarInt();
					AABB box = new AABB(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble());
					zones.add(new GravityZones.Zone(id, box, Direction.STREAM_CODEC.decode(buf), buf.readFloat(), buf.readBoolean()));
				}
				return new GravityZonesPayload(zoned, zones, buf.readUtf(), buf.readLong());
			});

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
