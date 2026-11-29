package dev.noclip.backrooms.mixin;

import com.mojang.brigadier.context.CommandContext;
import dev.noclip.backrooms.core.BackroomsDimensions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows commands such as {@code /execute in noclip_backrooms:level_0 run tp @s ...} to open (or reuse)
 * dynamic Backrooms level dimensions on demand (core.BackroomsDimensions).
 */
@Mixin(DimensionArgument.class)
public abstract class DimensionArgumentDynamic {
	@Inject(method = "getDimension", at = @At("HEAD"), cancellable = true)
	private static void noclipBackrooms$openDynamic(CommandContext<CommandSourceStack> ctx, String name,
			CallbackInfoReturnable<ServerLevel> cir) {
		Identifier id = ctx.getArgument(name, Identifier.class);
		ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, id);
		var server = ctx.getSource().getServer();
		if (server.getLevel(key) != null) return;
		String levelKey = BackroomsDimensions.key(key);
		if (levelKey != null && !BackroomsDimensions.isDynamic(key)) {
			ServerLevel opened = BackroomsDimensions.open(server, levelKey);
			if (opened != null) cir.setReturnValue(opened);
		}
	}
}
