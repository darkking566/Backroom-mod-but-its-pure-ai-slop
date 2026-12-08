package dev.noclip.backrooms.level7;

import com.mojang.serialization.Codec;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.sounds.SoundEvents;

/**
 * The Sunken Colossus's Captain's Safe (#11): heavy bolted steel that stays intact when unsealed and tracks opened
 * safes per player so everyone gets one claim instead of blowing up the block on first click.
 */
public final class Level7CaptainSafeBlock extends Level7CacheBlock {
	public static final AttachmentType<List<Long>> OPENED = AttachmentRegistry.create(
			Level7.id("l7_captain_safes_opened"),
			builder -> builder.initializer(List::of).persistent(Codec.LONG.listOf()).copyOnDeath());

	public Level7CaptainSafeBlock(Properties properties) {
		super(properties, 15, OPENED, "blocks/l7_captain_safe",
				Level7Sounds.SAFE_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE,
				"message.noclip_backrooms.l7_captain_safe.opened",
				"message.noclip_backrooms.l7_captain_safe.empty");
	}
}
