package dev.noclip.backrooms.core.field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PhotoImageTest {
	@Test
	void hasTheStatedSizeAndKeepsLeftAndRightApart() {
		// A wide screen, red on the left, blue on the right.
		byte[] image = PhotoImage.develop((x, y) -> x < 960 ? 0xC02020 : 0x2020C0, 1920, 1080, 7L, 0, (u, v) -> 6);
		assertEquals(PhotoImage.BYTES, image.length);
		int left = PhotoImage.argb(image, 20, PhotoImage.HEIGHT / 2), right = PhotoImage.argb(image, PhotoImage.WIDTH - 20, PhotoImage.HEIGHT / 2);
		assertTrue((left >> 16 & 255) > (left & 255) + 40, "left should be red");
		assertTrue((right & 255) > (right >> 16 & 255) + 20, "right should be blue");
	}

	@Test
	void oldPhotosAreStillReadable() {
		byte[] old = new byte[PhotoImage.OLD_BYTES];
		old[old.length - 2] = (byte) 0xF8; // the last pixel pure red in RGB565
		byte[] image = PhotoImage.upgrade(old);
		assertEquals(PhotoImage.BYTES, image.length);
		assertEquals(0xFFFF0000, PhotoImage.argb(image, PhotoImage.WIDTH - 20, PhotoImage.HEIGHT - 2));
		assertEquals(0xFF000000, PhotoImage.argb(image, 0, 0));
	}

	@Test
	void developsScreensSmallerThanThePhoto() {
		assertEquals(PhotoImage.BYTES, PhotoImage.develop((x, y) -> {
			assertTrue(x >= 0 && x < 60 && y >= 0 && y < 90);
			return 0;
		}, 60, 90, 1L, 0, (u, v) -> 6).length);
	}

	@Test
	void exposureBrightensAndDarkens() {
		assertTrue(middle(1) > middle(0) + 30, "a stop up should be brighter");
		assertTrue(middle(0) > middle(-1) + 15, "a stop down should be darker");
	}

	private static int middle(float exposure) {
		byte[] image = PhotoImage.develop((x, y) -> 0x505050, 320, 240, 3L, exposure, (u, v) -> 6);
		return PhotoImage.argb(image, PhotoImage.WIDTH / 2, PhotoImage.HEIGHT / 2) >> 8 & 255;
	}

	@Test
	void theFlashLightsWhatIsNearAndLetsTheRestFallAway() {
		// The same dim grey everywhere; the left half close by, the right half far off.
		byte[] image = PhotoImage.develop((x, y) -> 0x303030, 300, 200, 5L, 0, (u, v) -> u < 0.5 ? 2 : 30);
		int near = PhotoImage.argb(image, 100, 108) >> 8 & 255, far = PhotoImage.argb(image, 224, 108) >> 8 & 255;
		assertTrue(near > far + 45, "near " + near + ", far " + far);
		assertTrue((PhotoImage.argb(image, 224, 108) & 255) < far, "shadows lean olive: short on blue");
	}

	@Test
	void aFigureComesOutDarkAndHidesBehindWhatIsNearer() {
		// Bright grey everywhere; the right half of the frame is a wall 2 blocks off, the rest 30 off.
		PhotoImage.Depth depth = (u, v) -> u > 0.5 ? 2 : 30;
		PhotoImage.Ghost free = PhotoImage.figure(0.3, 0.2, 0.9, 10, depth), hidden = PhotoImage.figure(0.7, 0.2, 0.9, 10, depth);
		byte[] plain = PhotoImage.develop((x, y) -> 0xB0B0B0, 300, 200, 4L, 0, depth);
		byte[] haunted = PhotoImage.develop((x, y) -> 0xB0B0B0, 300, 200, 4L, 0, depth, free);
		byte[] behind = PhotoImage.develop((x, y) -> 0xB0B0B0, 300, 200, 4L, 0, depth, hidden);
		int chestX = (int) (0.3 * PhotoImage.WIDTH), chestY = (int) (0.45 * PhotoImage.HEIGHT);
		int lit = PhotoImage.argb(plain, chestX, chestY) >> 8 & 255, dark = PhotoImage.argb(haunted, chestX, chestY) >> 8 & 255;
		assertTrue(dark < lit - 80, "figure " + dark + ", place " + lit);
		// Beside the figure, the picture is what it was.
		assertEquals(PhotoImage.argb(plain, chestX + 60, chestY), PhotoImage.argb(haunted, chestX + 60, chestY));
		int wallX = (int) (0.7 * PhotoImage.WIDTH);
		assertEquals(PhotoImage.argb(plain, wallX, chestY), PhotoImage.argb(behind, wallX, chestY), "a figure behind a near wall does not show");
		assertEquals(null, PhotoImage.figure(0.5, 0.5, 0.5, 10, depth));
	}

	@Test
	void zoomNarrowsTheFrameAndIsKeptInRange() {
		assertEquals(Math.cos(Math.toRadians(25)), PhotoImage.minDot(25, 1), 1e-9);
		assertTrue(PhotoImage.minDot(25, 4) > PhotoImage.minDot(25, 2));
		assertEquals(1, PhotoImage.clampZoom(Float.NaN));
		assertEquals(1, PhotoImage.clampZoom(-3));
		assertEquals(PhotoImage.MAX_ZOOM, PhotoImage.clampZoom(99));
	}
}
