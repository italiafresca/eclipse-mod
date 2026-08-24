package com.michele.eclipse.client.mixin;

import com.michele.eclipse.client.ClientEclipse;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla only rebuilds the lightmap when a tick has elapsed, so world
 * brightness would step 20 times a second. While an eclipse is running it is
 * rebuilt every frame instead, which is what makes the light fade continuously.
 * It is a 16x16 texture, so this costs nothing worth measuring.
 */
@Mixin(LightTexture.class)
public abstract class LightTextureMixin {

	@Shadow
	private boolean updateLightTexture;

	@Inject(method = "updateLightTexture", at = @At("HEAD"))
	private void eclipse$refreshEveryFrame(float partialTick, CallbackInfo ci) {
		if (ClientEclipse.isActive()) {
			this.updateLightTexture = true;
		}
	}
}
