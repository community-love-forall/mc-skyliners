package dev.skyliners.mixin;

import dev.skyliners.client.ShipWeather;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class LevelMixin {
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
    private void skyliners$fairOverClouds(float delta, CallbackInfoReturnable<Float> info) {
        if ((Object) this instanceof ClientLevel client) {
            info.setReturnValue(info.getReturnValue() * ShipWeather.seen(client));
        }
    }
}
