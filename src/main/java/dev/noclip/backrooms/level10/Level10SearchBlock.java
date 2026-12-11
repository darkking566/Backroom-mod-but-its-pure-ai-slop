package dev.noclip.backrooms.level10;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Something in a barn that is searched once, not broken open (core/Treasure: no chest in the Backrooms is broken): a
 * keg of rusty nails, an M.E.G. supply crate, a farmhouse cupboard (docs/5-樓層/017-Level10-豐裕麥田.md 三.4). It keeps
 * no block entity: the world generator places plain states.
 */
public class Level10SearchBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<Level10SearchBlock> CODEC = simpleCodec(p -> new Level10SearchBlock(p, Find.KEG, Block.box(0, 0, 0, 16, 16, 16)));
	public static final BooleanProperty SEARCHED = BooleanProperty.create("searched");

	/** What a search turns up. */
	public enum Find {
		KEG, MEG, CUPBOARD;

		ItemStack roll(RandomSource r) {
			float f = r.nextFloat();
			return switch (this) {
				// 三.4: nails for the taking, now and then a hammer's worth of scrap
				case KEG -> f < 0.85F ? own("rusty_nail", 2 + r.nextInt(4)) : own("scrap_metal", 1);
				// M.E.G.'s barns were stocked for a week at a time (三.3)
				case MEG -> f < 0.35F ? own("almond_water", 1 + r.nextInt(2)) : f < 0.6F ? own("bandage", 1 + r.nextInt(2))
						: f < 0.8F ? own("battery_cell", 1) : f < 0.92F ? new ItemStack(Items.BREAD, 2 + r.nextInt(3)) : own("bio_scanner", 1);
				case CUPBOARD -> f < 0.3F ? new ItemStack(Level10Items.WHEAT_BUNDLE, 1 + r.nextInt(3)) : f < 0.5F ? new ItemStack(Items.CANDLE, 1)
						: f < 0.62F ? new ItemStack(Items.STRING, 1 + r.nextInt(2)) : f < 0.7F ? own("rags", 1) : ItemStack.EMPTY;
			};
		}
	}

	private final Find find;
	private final Map<Direction, VoxelShape> shapes;

	public Level10SearchBlock(Properties properties, Find find, VoxelShape north) {
		super(properties);
		this.find = find;
		this.shapes = Shapes.rotateHorizontal(north);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SEARCHED, false));
	}

	static ItemStack own(String id, int count) {
		return new ItemStack(BuiltInRegistries.ITEM.getValue(dev.noclip.backrooms.BackroomsMod.id(id)), count);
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
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// placed by a player it is an empty one
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(SEARCHED, true);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state.getValue(FACING));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		level.playSound(null, pos, find == Find.KEG ? SoundEvents.CHAIN_HIT : SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7F, 0.8F);
		ItemStack found = state.getValue(SEARCHED) ? ItemStack.EMPTY : find.roll(level.getRandom());
		if (!state.getValue(SEARCHED)) level.setBlock(pos, state.setValue(SEARCHED, true), Block.UPDATE_ALL);
		if (found.isEmpty() || found.getItem() == Items.AIR) {
			sp.sendOverlayMessage(Component.translatable("message.noclip_backrooms.level10.searched"));
		} else {
			Block.popResourceFromFace(level, pos, state.getValue(FACING), found);
		}
		return InteractionResult.SUCCESS;
	}
}
