package dev.pingu.client.mixin;

import dev.pingu.client.Festive;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void pingu$tintFog(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darkness, ClientLevel level, CallbackInfoReturnable<Vector4f> cir) {
		Festive.tintFog(cir.getReturnValue());
	}
}
