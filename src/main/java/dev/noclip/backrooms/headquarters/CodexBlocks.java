package dev.noclip.backrooms.headquarters;

import dev.noclip.backrooms.BackroomsMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The codex's blocks: its frames and the memorial. No items: they stand in the headquarters and nowhere else. */
public final class CodexBlocks {
	public static final Block FRAME = Blocks.register(ResourceKey.create(Registries.BLOCK, BackroomsMod.id("codex_frame")),
			CodexFrameBlock::new, Properties.of().mapColor(MapColor.WOOD).strength(-1.0F, 3600000.0F).noLootTable()
					.noOcclusion().noCollision().sound(SoundType.WOOD));
	public static final BlockEntityType<CodexFrameBlockEntity> FRAME_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			BackroomsMod.id("codex_frame"), FabricBlockEntityTypeBuilder.create(CodexFrameBlockEntity::new, FRAME).build());
	public static final Block MEMORIAL = Blocks.register(ResourceKey.create(Registries.BLOCK, BackroomsMod.id("memorial_stone")),
			MemorialBlock::new, Properties.of().mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).noLootTable()
					.noOcclusion().sound(SoundType.STONE));

	private CodexBlocks() {
	}

	static void register() {
		// Loading the class registers the blocks.
	}

	/** The memorial: a stone on a plinth; right-click to read the names on it. */
	static final class MemorialBlock extends Block {
		private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

		MemorialBlock(Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (player instanceof ServerPlayer reader) Memorial.read(reader);
			return InteractionResult.SUCCESS;
		}
	}
}
