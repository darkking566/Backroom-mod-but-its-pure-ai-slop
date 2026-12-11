package dev.noclip.backrooms.level9;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A kitchen cupboard in a house (四.3): searched once, it may hold almond water — some of it long past its date (四.9) —
 * or something to eat. The doors squeak, and the watch hears it.
 */
public class Level9CupboardBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level9CupboardBlock> CODEC = simpleCodec(Level9CupboardBlock::new);
	public static final BooleanProperty SEARCHED = BooleanProperty.create("searched");
	/** Of the almond water found, this much is expired (四.9: 一部分過期, 暫定). */
	static final float EXPIRED = 0.4F;

	public Level9CupboardBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SEARCHED, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, SEARCHED);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7F, 0.7F);
		if (state.getValue(SEARCHED)) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level9.cupboard_empty"));
			return InteractionResult.SUCCESS;
		}
		level.setBlock(pos, state.setValue(SEARCHED, true), Block.UPDATE_ALL);
		Level9Watch.noise(sp, Level9Watch.BREAK);
		float r = level.getRandom().nextFloat();
		ItemStack found = ItemStack.EMPTY;
		if (sampleStore((ServerLevel) level, pos)) {
			// Site 9.4's sample store: what M.E.G. left behind down there is rarer, and something is always left
			String[] rare = {"almond_elixir", "battery_cell", "bandage", "bio_scanner", "almond_water"};
			String id = rare[r < 0.1F ? 3 : r < 0.3F ? 0 : r < 0.55F ? 1 : r < 0.8F ? 2 : 4];
			found = new ItemStack(BuiltInRegistries.ITEM.getValue(dev.noclip.backrooms.BackroomsMod.id(id)));
		} else if (r < 0.45F) {
			found = level.getRandom().nextFloat() < EXPIRED ? new ItemStack(Level9Items.EXPIRED_ALMOND_WATER)
					: new ItemStack(BuiltInRegistries.ITEM.getValue(dev.noclip.backrooms.BackroomsMod.id("almond_water")));
		} else if (r < 0.7F) {
			found = new ItemStack(level.getRandom().nextBoolean() ? Items.BREAD : Items.DRIED_KELP, 1 + level.getRandom().nextInt(2));
		}
		if (found.isEmpty()) sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level9.cupboard_empty"));
		else Block.popResourceFromFace(level, pos, state.getValue(FACING), found);
		return InteractionResult.SUCCESS;
	}

	/** Whether this cabinet is in Site 9.4's research level, under its offices. */
	static boolean sampleStore(ServerLevel level, BlockPos pos) {
		Level9Places.Place o = Level9.is(level) ? Level9Camp.place(level, pos) : null;
		if (o == null || o.kind() != Level9Places.Kind.S94) return false;
		return pos.getY() < Level9Places.floor(Level9ChunkGenerator.planSeed(level.getChunkSource().randomState()), o);
	}
}
