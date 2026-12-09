package dev.noclip.backrooms.core.gravity;

import net.minecraft.core.Direction;

/** Every entity's gravity direction, kept in a plain field so the per-move check costs nothing (mixin.EntityGravity). */
public interface GravityHolder {
	Direction noclip$gravity();

	void noclip$setGravity(Direction gravity);
}
