package dev.noclip.backrooms.headquarters;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** One frame of the codex: which level it is for, and the photo hung in it (the photo itself, given back when taken down). */
public final class CodexFrameBlockEntity extends BlockEntity {
	private String level = "";
	private ItemStack photo = ItemStack.EMPTY;

	public CodexFrameBlockEntity(BlockPos pos, BlockState state) {
		super(CodexBlocks.FRAME_ENTITY, pos, state);
	}

	public String level() {
		return level;
	}

	public ItemStack photo() {
		return photo;
	}

	void setLevel(String level) {
		this.level = level;
		changed();
	}

	void setPhoto(ItemStack photo) {
		this.photo = photo.copy();
		changed();
	}

	private void changed() {
		setChanged();
		if (getLevel() != null && !getLevel().isClientSide()) {
			getLevel().sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putString("level", level);
		if (!photo.isEmpty()) out.store("photo", ItemStack.CODEC, photo);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		level = in.getStringOr("level", "");
		photo = in.read("photo", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
