package com.michele.eclipse.client.mixin;

import com.michele.eclipse.EclipseMath;
import com.michele.eclipse.client.ClientEclipse;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Where the world actually goes dark.
 *
 * Every environment value the renderer reads - lightmap strength, sky colour,
 * fog colour, star brightness - comes through this one call, already carrying
 * the partial tick. Modulating it here darkens the whole scene continuously and
 * consistently, with no shaders and nothing that looks unlike nightfall.
 */
@Mixin(EnvironmentAttributeProbe.class)
public abstract class EnvironmentAttributeProbeMixin {

	/** Sky colour at totality: deep twilight rather than black. */
	private static final int ECLIPSE_SKY = ARGB.color(255, 8, 11, 26);
	/** Fog picks up a slightly lighter slate so the horizon still reads. */
	private static final int ECLIPSE_FOG = ARGB.color(255, 14, 18, 32);

	@Inject(method = "getValue", at = @At("RETURN"), cancellable = true)
	private void eclipse$darken(EnvironmentAttribute<?> attribute, float partialTick,
	                            CallbackInfoReturnable<Object> cir) {
		// the integrated server shares this class; only the rendering client should dim
		if (!RenderSystem.isOnRenderThread()) {
			return;
		}

		float darkness = ClientEclipse.darkness(partialTick);
		if (darkness <= 0.0F) {
			return;
		}

		Object value = cir.getReturnValue();
		if (attribute == EnvironmentAttributes.SKY_LIGHT_FACTOR) {
			cir.setReturnValue((Float)value * (1.0F - darkness));
		} else if (attribute == EnvironmentAttributes.SKY_COLOR) {
			cir.setReturnValue(blend((Integer)value, ECLIPSE_SKY, darkness));
		} else if (attribute == EnvironmentAttributes.FOG_COLOR) {
			cir.setReturnValue(blend((Integer)value, ECLIPSE_FOG, darkness));
		} else if (attribute == EnvironmentAttributes.STAR_BRIGHTNESS) {
			cir.setReturnValue(Math.max((Float)value, EclipseMath.starBrightness(darkness)));
		}
	}

	/** Gamma-correct blend towards {@code target}, keeping the original alpha. */
	private static int blend(int colour, int target, float amount) {
		return ARGB.color(ARGB.alpha(colour), ARGB.srgbLerp(amount, colour, target));
	}
}
