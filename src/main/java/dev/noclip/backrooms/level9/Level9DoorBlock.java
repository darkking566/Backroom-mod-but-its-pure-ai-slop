package dev.noclip.backrooms.level9;

import dev.noclip.backrooms.core.ServerState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A house's front door (四.3: doors locked, windows sealed). Locked, it is picked by holding use on it for
 * {@value #PICK_TICKS} ticks, with or without something in hand (vanilla skips a block's use when you crouch holding an
 * item, so crouching is not asked for); the rattle is loud enough for the watch (B08). Unlocked, it is an ordinary door.
 */
public class Level9DoorBlock extends DoorBlock {
	public static final BooleanProperty LOCKED = BooleanProperty.create("locked");
	static final int PICK_TICKS = 60;
	/** Holding use repeats every 4 ticks; a longer gap means the player let go. */
	private static final int GAP = 10;
	/** Who is picking what: {door pos, first tick, last tick}. */
	private static final Map<UUID, long[]> PICKING = ServerState.track(new HashMap<>());

	public Level9DoorBlock(BlockSetType type, Properties properties) {
		super(type, properties);
		registerDefaultState(defaultBlockState().setValue(LOCKED, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LOCKED);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		return state.getValue(LOCKED) ? pick(state, level, pos, player) : super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(LOCKED)) return pick(state, level, pos, player);
		// the cannibals hold their front doors shut while they close in on a guest (Level9Camp)
		if (player instanceof ServerPlayer sp && level instanceof net.minecraft.server.level.ServerLevel sl && Level9.is(level)) {
			if (Level9Camp.sealed(sl, pos)) {
				sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.l9.cannibal.held"));
				return InteractionResult.SUCCESS;
			}
			if (Level9Camp.place(sl, pos) != null) return super.useWithoutItem(state, level, pos, player, hit);
		}
		// 四.3 (Wikidot): stepping into a house now and then puts you somewhere else entirely
		if (!state.getValue(OPEN) && player instanceof ServerPlayer sp && Level9.is(level) && level.getRandom().nextFloat() < TO_53) {
			dev.noclip.backrooms.core.LevelExits.use(sp, "53");
		}
		return super.useWithoutItem(state, level, pos, player, hit);
	}

	/** The chance an opened house door leads to Level 53 (四.3, 暫定 1%). */
	static final float TO_53 = 0.01F;

	private InteractionResult pick(BlockState state, Level level, BlockPos pos, Player player) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
		long now = level.getGameTime();
		long[] p = PICKING.get(sp.getUUID());
		if (p == null || p[0] != lower.asLong() || now - p[2] > GAP) {
			p = new long[] {lower.asLong(), now, now};
			PICKING.put(sp.getUUID(), p);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level9.door_locked"));
			Level9Watch.noise(sp, Level9Watch.PICK);
		}
		p[2] = now;
		long held = now - p[1];
		level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.5F, 1.4F + level.getRandom().nextFloat() * 0.4F);
		if (held >= PICK_TICKS) {
			PICKING.remove(sp.getUUID());
			unlock(level, lower);
			level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7F, 1.6F);
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level9.door_picked"));
		} else if (held > 0) {
			sp.sendOverlayMessage(Component.literal("▮".repeat((int) (held * 10 / PICK_TICKS)) + "▯".repeat(10 - (int) (held * 10 / PICK_TICKS))));
		}
		return InteractionResult.SUCCESS;
	}

	/** Unlocks both halves. */
	static void unlock(Level level, BlockPos lower) {
		for (BlockPos at : new BlockPos[] {lower, lower.above()}) {
			BlockState s = level.getBlockState(at);
			if (s.getBlock() instanceof Level9DoorBlock) level.setBlock(at, s.setValue(LOCKED, false), Block.UPDATE_ALL);
		}
	}
}
