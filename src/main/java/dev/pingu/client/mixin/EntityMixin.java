package dev.pingu.client.mixin;

import dev.pingu.client.Combat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	/** Hit Boxes: makes living entities easier to target (singleplayer only, see Combat.allowed). */
	@Inject(method = "getPickRadius", at = @At("RETURN"), cancellable = true)
	private void pingu$grow(CallbackInfoReturnable<Float> cir) {
		float g = Combat.hitBoxGrow();
		if (g > 0f && (Object) this instanceof LivingEntity) cir.setReturnValue(cir.getReturnValue() + g);
	}
}
