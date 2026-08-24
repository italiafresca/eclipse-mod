package com.michele.eclipse.client.mixin;

import com.michele.eclipse.client.ClientEclipse;
import com.michele.eclipse.client.EclipseSkyRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {

	@Shadow
	@Final
	private TextureAtlas celestialsAtlas;

	/**
	 * Vanilla's sun keeps full strength through the partial phases so the moon
	 * eats it geometrically. It only drops once the core is covered, which takes
	 * the daylight aureole away and leaves the sprite's own glow as a halo around
	 * the black moon.
	 */
	@ModifyVariable(method = "renderSun", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float eclipse$dimSun(float alpha) {
		return alpha * ClientEclipse.sunAlpha(ClientEclipse.partialTick());
	}

	/** The moon is in front of the sun now, so it cannot also be across the sky. */
	@ModifyVariable(method = "renderMoon", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float eclipse$hideVanillaMoon(float alpha) {
		return alpha * (1.0F - ClientEclipse.handover(ClientEclipse.partialTick()));
	}

	/**
	 * Injected after the stars so the moon occludes those too, and drawn with the
	 * sun's own rotation so its offset is a straight slide across the sky plane.
	 */
	@Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
	private void eclipse$renderEclipse(PoseStack poseStack, float sunAngle, float moonAngle, float starAngle,
	                                   MoonPhase moonPhase, float rainBrightness, float starBrightness,
	                                   CallbackInfo ci) {
		EclipseSkyRenderer.render(poseStack, sunAngle, rainBrightness, this.celestialsAtlas,
				ClientEclipse.partialTick());
	}
}
