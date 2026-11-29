package dev.noclip.backrooms.core.field;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.Test;

class TapeDataTest {
	@Test
	void goesThroughChunksAndBack() throws IOException {
		byte[] frame = new byte[40_000];
		Arrays.fill(frame, (byte) 7);
		var cue = new TapeData.Cue(1, Identifier.parse("minecraft:block.iron_door.open"), SoundSource.BLOCKS, 1, 1, 0, 0, -3, true);
		byte[] bytes = new TapeData(2, List.of(frame), List.of(cue)).encode();
		assertEquals(2, TapeData.chunks(bytes));
		var assembly = new TapeData.Assembly();
		assertNull(assembly.add(0, 2, TapeData.chunk(bytes, 0)));
		TapeData back = TapeData.decode(assembly.add(1, 2, TapeData.chunk(bytes, 1)));
		assertArrayEquals(frame, back.frames().getFirst());
		assertEquals(List.of(cue), back.cues());
	}

	@Test
	void refusesWhatIsNotATape() throws IOException {
		byte[] good = new TapeData(2, List.of(new byte[10]), List.of()).encode();
		assertThrows(IOException.class, () -> TapeData.decode(Arrays.copyOf(good, good.length - 1)));
		assertThrows(IOException.class, () -> TapeData.decode(Arrays.copyOf(good, good.length + 1)));
		assertThrows(IOException.class, () -> TapeData.decode(new byte[64]));
		assertThrows(IOException.class, () -> TapeData.decode(new TapeData(2, List.of(new byte[TapeData.MAX_FRAME + 1]), List.of()).encode()));
		assertThrows(IOException.class, () -> new TapeData.Assembly().add(1, 2, new byte[1]));
	}
}
