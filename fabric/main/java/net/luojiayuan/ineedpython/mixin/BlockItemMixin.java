package net.luojiayuan.ineedpython.mixin;

import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.luojiayuan.ineedpython.runtime.EventData;
import net.luojiayuan.ineedpython.runtime.EventNames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fires the datapack Python block_place event after a successful block placement. */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {

    @Inject(method = "place", at = @At("RETURN"))
    private void ineedpython$afterPlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = cir.getReturnValue();
        if (result == null || !result.consumesAction()) {
            return;
        }
        Level level = context.getLevel();
        if (level.isClientSide() || !(context.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = context.getClickedPos();
        INeedPythonRuntime.dispatch(EventNames.BLOCK_PLACE, EventData.block(
                EventNames.BLOCK_PLACE,
                player.getName().getString(),
                player.getUUID().toString(),
                String.valueOf(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock())),
                pos.getX() + " " + pos.getY() + " " + pos.getZ()));
    }
}
