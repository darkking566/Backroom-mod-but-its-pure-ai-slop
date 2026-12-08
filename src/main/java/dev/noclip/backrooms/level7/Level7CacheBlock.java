package dev.noclip.backrooms.level7;

import com.mojang.serialization.Codec;
import dev.noclip.backrooms.props.SunkenBigPropBlock;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Reusable non-destructive Level 7 supply container: stays intact in the world when opened and tracks claimed
 * positions per player so each diver can loot it once without floating drops lost in the current.
 */
public class Level7CacheBlock extends SunkenBigPropBlock {
	public static final AttachmentType<List<Long>> OPENED = AttachmentRegistry.create(
			Level7.id("l7_caches_opened"),
			builder -> builder.initializer(List::of).persistent(Codec.LONG.listOf()).copyOnDeath());

	/** Claims kept per player; the oldest go first (they belong to seas long gone). */
	static final int MAX_CLAIMS = 256;

	private final AttachmentType<List<Long>> openedAttachment;
	private final ResourceKey<LootTable> lootTable;
	private final SoundEvent openSound;
	private final SoundEvent emptySound;
	private final String openedKey;
	private final String emptyKey;

	public Level7CacheBlock(Properties properties, int heightPx, String lootTablePath,
			SoundEvent openSound, SoundEvent emptySound, String openedKey, String emptyKey) {
		this(properties, heightPx, OPENED, lootTablePath, openSound, emptySound, openedKey, emptyKey);
	}

	protected Level7CacheBlock(Properties properties, int heightPx, AttachmentType<List<Long>> openedAttachment,
			String lootTablePath, SoundEvent openSound, SoundEvent emptySound, String openedKey, String emptyKey) {
		super(properties, 1, 1, heightPx);
		this.openedAttachment = openedAttachment;
		this.lootTable = ResourceKey.create(Registries.LOOT_TABLE, Level7.id(lootTablePath));
		this.openSound = openSound;
		this.emptySound = emptySound;
		this.openedKey = openedKey;
		this.emptyKey = emptyKey;
	}

	/**
	 * What a claim remembers: the position in this Level 7. Every new instance has a new seed and so a new sea, and a
	 * cache that lands where one stood before (the wreck's are fixed inside its region) is a new cache.
	 */
	public static long claimKey(ServerLevel level, BlockPos pos) {
		return pos.asLong() ^ it.unimi.dsi.fastutil.HashCommon.mix(Level7ChunkGenerator.planSeed(level.getChunkSource().randomState()));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		long key = claimKey(server, pos);
		List<Long> opened = sp.getAttachedOrElse(openedAttachment, List.of());
		if (opened.contains(key)) {
			server.playSound(null, pos, emptySound, SoundSource.BLOCKS, 0.7F, 0.75F);
			sp.sendOverlayMessage(Component.translatable(emptyKey));
			return InteractionResult.SUCCESS;
		}
		LootTable table = server.getServer().reloadableRegistries().getLootTable(lootTable);
		LootParams params = new LootParams.Builder(server)
				.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
				.withParameter(LootContextParams.BLOCK_STATE, state)
				.withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
				.withOptionalParameter(LootContextParams.THIS_ENTITY, sp)
				.create(LootContextParamSets.BLOCK);
		for (ItemStack reward : table.getRandomItems(params)) {
			sp.getInventory().placeItemBackInInventory(reward);
		}
		List<Long> next = new ArrayList<>(opened);
		next.add(key);
		if (next.size() > MAX_CLAIMS) next.subList(0, next.size() - MAX_CLAIMS).clear();
		sp.setAttached(openedAttachment, next);
		server.playSound(null, pos, openSound, SoundSource.BLOCKS, 0.95F, 1.0F);
		sp.sendOverlayMessage(Component.translatable(openedKey));
		return InteractionResult.SUCCESS;
	}
}
