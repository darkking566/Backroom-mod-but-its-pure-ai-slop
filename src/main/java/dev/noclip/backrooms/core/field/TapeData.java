package dev.noclip.backrooms.core.field;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

/**
 * What is on a video tape: JPEG frames and the sounds heard, as one block of bytes. It comes from a client, so
 * {@link #decode} refuses anything out of bounds.
 */
public record TapeData(float seconds, List<byte[]> frames, List<Cue> cues) {
	public static final int WIDTH = 320, HEIGHT = 240, FPS = 12, MAX_SECONDS = 30;
	public static final int MAX_CUES = 600, MAX_FRAME = 64 * 1024, MAX_BYTES = 12 * 1024 * 1024;
	/** A packet's worth, under the 32767 bytes a client may send at once. */
	public static final int CHUNK = 30_000;
	private static final int MAGIC = 0x54415031;

	/** A sound heard while recording: when, what, and where from the camera (listener space). */
	public record Cue(float at, Identifier id, SoundSource source, float volume, float pitch, float x, float y, float z, boolean linear) {
	}

	public byte[] encode() throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes);
		out.writeInt(MAGIC);
		out.writeFloat(seconds);
		out.writeInt(frames.size());
		for (byte[] frame : frames) {
			out.writeInt(frame.length);
			out.write(frame);
		}
		out.writeInt(cues.size());
		for (Cue cue : cues) {
			out.writeFloat(cue.at());
			out.writeUTF(cue.id().toString());
			out.writeByte(cue.source().ordinal());
			out.writeFloat(cue.volume());
			out.writeFloat(cue.pitch());
			out.writeFloat(cue.x());
			out.writeFloat(cue.y());
			out.writeFloat(cue.z());
			out.writeBoolean(cue.linear());
		}
		return bytes.toByteArray();
	}

	public static TapeData decode(byte[] bytes) throws IOException {
		check(bytes.length <= MAX_BYTES);
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
		check(in.readInt() == MAGIC);
		float seconds = within(in.readFloat(), 0, MAX_SECONDS + 5);
		int count = in.readInt();
		check(count > 0 && count <= (MAX_SECONDS + 5) * FPS);
		List<byte[]> frames = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			int length = in.readInt();
			check(length > 0 && length <= MAX_FRAME);
			byte[] frame = new byte[length];
			in.readFully(frame);
			frames.add(frame);
		}
		int heard = in.readInt();
		check(heard >= 0 && heard <= MAX_CUES);
		List<Cue> cues = new ArrayList<>(heard);
		SoundSource[] sources = SoundSource.values();
		for (int i = 0; i < heard; i++) {
			float at = within(in.readFloat(), 0, MAX_SECONDS + 5);
			Identifier id = Identifier.tryParse(in.readUTF());
			int source = in.readUnsignedByte();
			check(id != null && source < sources.length);
			cues.add(new Cue(at, id, sources[source], within(in.readFloat(), 0, 4), within(in.readFloat(), 0.5F, 2),
					within(in.readFloat(), -256, 256), within(in.readFloat(), -256, 256), within(in.readFloat(), -256, 256), in.readBoolean()));
		}
		check(in.read() < 0);
		return new TapeData(seconds, frames, cues);
	}

	/** Clamps a finite number into range; refuses the others. */
	private static float within(float value, float min, float max) throws IOException {
		check(Float.isFinite(value));
		return Math.max(min, Math.min(max, value));
	}

	private static void check(boolean ok) throws IOException {
		if (!ok) throw new IOException("not a video tape");
	}

	public static int chunks(byte[] bytes) {
		return (bytes.length + CHUNK - 1) / CHUNK;
	}

	public static byte[] chunk(byte[] bytes, int index) {
		return Arrays.copyOfRange(bytes, index * CHUNK, Math.min(bytes.length, (index + 1) * CHUNK));
	}

	/** Puts chunks back together; they come in order. */
	public static final class Assembly {
		private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		private int next;

		/** The whole block once the last chunk is in, else null. Throws on a chunk out of turn or too much. */
		public byte[] add(int index, int total, byte[] data) throws IOException {
			check(index == next && index < total && total <= MAX_BYTES / CHUNK + 1 && data.length <= CHUNK && bytes.size() + data.length <= MAX_BYTES);
			bytes.write(data);
			return ++next == total ? bytes.toByteArray() : null;
		}
	}
}
