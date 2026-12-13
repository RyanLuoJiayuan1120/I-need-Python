package net.luojiayuan.ineedpython.mixin;

import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.luojiayuan.ineedpython.runtime.EventData;
import net.luojiayuan.ineedpython.runtime.EventNames;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fires the datapack Python advancement_grant event when an advancement is awarded. */
@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsMixin {

    @Shadow
    @Final
    private ServerPlayer player;

    @Inject(method = "award", at = @At("RETURN"))
    private void ineedpython$afterAward(AdvancementHolder advancement, String criterion,
                                        CallbackInfoReturnable<Boolean> cir) {
        if (advancement == null || !Boolean.TRUE.equals(cir.getReturnValue())) {
            return;
        }
        INeedPythonRuntime.dispatch(EventNames.ADVANCEMENT_GRANT, EventData.advancement(
                player.getName().getString(),
                player.getUUID().toString(),
                advancement.id().toString()));
    }
}
