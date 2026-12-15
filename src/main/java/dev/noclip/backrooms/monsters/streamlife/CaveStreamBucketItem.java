package dev.noclip.backrooms.monsters.streamlife;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Water bucket holding a captured blind cave-stream critter; right-clicking releases both water and the critter.
 */
public class CaveStreamBucketItem extends Item {
	private final Supplier<EntityType<? extends CaveStreamCritter>> entityType;

	public CaveStreamBucketItem(Properties properties, Supplier<EntityType<? extends CaveStreamCritter>> entityType) {
		super(properties);
		this.entityType = entityType;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos clicked = context.getClickedPos();
		Direction face = context.getClickedFace();
		BlockPos place = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(face);
		BlockState targetState = level.getBlockState(place);
		if (!targetState.isAir() && !targetState.canBeReplaced() && !targetState.is(Blocks.WATER)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			if (targetState.isAir() || (targetState.canBeReplaced() && !targetState.is(Blocks.WATER))) {
				level.setBlock(place, Blocks.WATER.defaultBlockState(), 3);
			}
			CaveStreamCritter critter = entityType.get().create(server, EntitySpawnReason.BUCKET);
			if (critter != null) {
				critter.snapTo(place.getX() + 0.5, place.getY() + 0.1, place.getZ() + 0.5,
						server.getRandom().nextFloat() * 360.0F, 0.0F);
				critter.setPersistenceRequired();
				server.addFreshEntity(critter);
			}
			server.playSound(null, place, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.PLAYERS, 0.9F, 1.05F);
			Player player = context.getPlayer();
			if (player != null && !player.getAbilities().instabuild) {
				player.setItemInHand(context.getHand(), new ItemStack(Items.BUCKET));
			}
		}
		return InteractionResult.SUCCESS;
	}
}
