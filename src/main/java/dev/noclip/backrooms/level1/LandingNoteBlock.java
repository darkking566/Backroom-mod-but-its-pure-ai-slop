package dev.noclip.backrooms.level1;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A note lying on the floor near where people come out in Level 1 (docs/1-遊戲玩法/README.md, "Level 1 落點附近的紙條"):
 * right-click to read it. What it says depends on where it lies (LandingNotes), so it stays in the world for the next
 * person, and it cannot be broken or carried off.
 */
final class LandingNoteBlock extends Block {
	/** Two kinds, written apart: where the way on is, and a rumour of who else is down here. */
	enum Kind implements StringRepresentable {
		EXIT, RUMOR;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
	/** Which wording of the note. */
	static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, LandingNotes.VARIANTS - 1);
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 0.5, 13);

	LandingNoteBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(KIND, Kind.EXIT).setValue(VARIANT, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, KIND, VARIANT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer reader) {
			LandingNotes.read(server, reader, pos, state);
			level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8F, 1.1F);
		}
		return InteractionResult.SUCCESS;
	}
}
