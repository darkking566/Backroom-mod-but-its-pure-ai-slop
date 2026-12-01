package dev.noclip.backrooms.level5;

/** Phase 1 exits out of Level 5 (back to Level 4 via the old stairwell or Level 3 via the brass elevator). */
enum Level5Exit {
	STAIRS_4("4"),
	ELEVATOR_3("3");

	final String level;

	Level5Exit(String level) {
		this.level = level;
	}
}
