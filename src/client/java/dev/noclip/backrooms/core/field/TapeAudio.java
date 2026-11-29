package dev.noclip.backrooms.core.field;

import dev.noclip.backrooms.BackroomsMod;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;

/** The sound of the tape: wobbling replayed sounds, hiss, and the narrow muffled band they all come through. */
public final class TapeAudio {
	private static volatile boolean muffled;
	private static volatile int filter;

	private TapeAudio() {
	}

	/** For tests: whether a source has been put through the filter. */
	static boolean filtered() {
		return filter != 0;
	}

	static void muffle(boolean on) {
		muffled = on;
	}

	/**
	 * Called on the sound thread as a source starts (mixin ChannelTape).
	 * shortcut: everything starting while a tape plays is muffled, and a long loop started then stays so until it ends.
	 */
	public static void started(int source) {
		if (!muffled || !ALC10.alcIsExtensionPresent(ALC10.alcGetContextsDevice(ALC10.alcGetCurrentContext()), "ALC_EXT_EFX")) return;
		// alIsFilter says yes to 0, the null filter.
		if (filter == 0 || !EXTEfx.alIsFilter(filter)) {
			filter = EXTEfx.alGenFilters();
			EXTEfx.alFilteri(filter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_BANDPASS);
			EXTEfx.alFilterf(filter, EXTEfx.AL_BANDPASS_GAIN, 0.9F);
			EXTEfx.alFilterf(filter, EXTEfx.AL_BANDPASS_GAINLF, 0.2F);
			EXTEfx.alFilterf(filter, EXTEfx.AL_BANDPASS_GAINHF, 0.08F);
		}
		AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, filter);
		AL10.alGetError();
	}

	/** A recorded sound played from the tape: placed around the listener as it was around the camera, its speed unsteady. */
	static final class Replay extends AbstractTickableSoundInstance {
		private final float base;
		private int age;

		Replay(TapeData.Cue cue) {
			super(SoundEvent.createVariableRangeEvent(cue.id()), cue.source(), RandomSource.create());
			this.volume = cue.volume();
			this.base = cue.pitch() * 0.96F;
			this.pitch = base;
			this.x = cue.x();
			this.y = cue.y();
			this.z = cue.z();
			this.relative = true;
			this.attenuation = cue.linear() ? Attenuation.LINEAR : Attenuation.NONE;
		}

		@Override
		public void tick() {
			age++;
			// Wow and flutter.
			pitch = base * (1 + 0.035F * Mth.sin(age * 0.5F) + 0.012F * Mth.sin(age * 2.3F));
		}
	}

	/** Tape hiss, made as it plays (sounds.json only names a streamed entry to hang it on). */
	static final class Hiss extends AbstractTickableSoundInstance {
		Hiss() {
			super(SoundEvent.createVariableRangeEvent(BackroomsMod.id("tape.hiss")), SoundSource.MASTER, RandomSource.create());
			this.volume = 0.5F;
			this.looping = true;
			this.relative = true;
			this.attenuation = Attenuation.NONE;
		}

		@Override
		public void tick() {
		}

		@Override
		public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeat) {
			return CompletableFuture.completedFuture(new Noise());
		}
	}

	private static final class Noise implements AudioStream {
		private static final AudioFormat FORMAT = new AudioFormat(22050, 16, 1, true, false);
		private final Random random = new Random();

		@Override
		public AudioFormat getFormat() {
			return FORMAT;
		}

		@Override
		public ByteBuffer read(int size) {
			ByteBuffer out = ByteBuffer.allocateDirect(size & ~1).order(ByteOrder.nativeOrder());
			while (out.hasRemaining()) out.putShort((short) (random.nextGaussian() * 700));
			return out.flip();
		}

		@Override
		public void close() {
		}
	}
}
