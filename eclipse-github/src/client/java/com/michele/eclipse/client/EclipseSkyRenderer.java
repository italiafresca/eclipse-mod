package com.michele.eclipse.client;

import java.util.OptionalDouble;
import java.util.OptionalInt;
import com.michele.eclipse.EclipseMath;
import com.michele.eclipse.EclipseSchedule;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Draws the eclipsing moon.
 *
 * No new art is involved: these are vanilla's own celestial sprites off the
 * celestials atlas, drawn as two quads.
 *
 *   - {@code moon/new_moon} whole, additively, exactly as vanilla draws the
 *     moon. Its core is nearly black, so under {@link RenderPipelines#CELESTIAL}'s
 *     additive blending this contributes only the faint blue halo;
 *   - {@code moon/full_moon}'s bright core alone, alpha blended so that it
 *     actually hides what is behind it, and dimmed by the colour modulator.
 *     Dimming rather than saturating is what makes the craters readable, so the
 *     moon looks like the moon instead of like a black square.
 *
 * The moon is scaled up relative to vanilla's, because vanilla's moon is smaller
 * than the sun and could never cover it.
 */
public final class EclipseSkyRenderer {

	/** Nearly black core, so drawn additively it leaves just the halo. */
	private static final Identifier HALO_SPRITE = Identifier.withDefaultNamespace("moon/new_moon");
	/** The recognisable moon face, with the craters vanilla draws on it. */
	private static final Identifier FACE_SPRITE = Identifier.withDefaultNamespace("moon/full_moon");
	/** Sub-rect of the sprite holding the bright core: the middle 25%. */
	private static final float CORE_MIN = 0.5F - EclipseMath.CORE_FRAC * 0.5F;
	private static final float CORE_MAX = 0.5F + EclipseMath.CORE_FRAC * 0.5F;
	/** Same height vanilla puts the sun and moon at. */
	private static final float SKY_DISTANCE = 100.0F;

	private static @Nullable TextureAtlasSprite bakedHalo;
	private static @Nullable TextureAtlasSprite bakedFace;
	private static @Nullable GpuBuffer haloQuad;
	private static @Nullable GpuBuffer coreQuad;

	private EclipseSkyRenderer() {
	}

	public static void render(PoseStack poseStack, float sunAngle, float rainBrightness,
	                          TextureAtlas atlas, float partialTick) {
		EclipseSchedule schedule = ClientEclipse.schedule();
		if (schedule == null) {
			return;
		}

		float offset = ClientEclipse.offset(partialTick);
		float alpha = EclipseMath.moonAlpha(offset) * rainBrightness * ClientEclipse.handover(partialTick);
		if (alpha <= 0.002F) {
			return;
		}

		prepare(atlas);

		float x = Mth.cos(schedule.pathAngle()) * offset * EclipseMath.SUN_CORE;
		float z = Mth.sin(schedule.pathAngle()) * offset * EclipseMath.SUN_CORE;

		// same frame vanilla renders the sun in, so the offset is a pure sky-plane slide
		poseStack.pushPose();
		poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
		poseStack.mulPose(Axis.XP.rotation(sunAngle));

		float brightness = EclipseMath.moonBrightness(ClientEclipse.coverage(partialTick));
		draw(poseStack, haloQuad, RenderPipelines.CELESTIAL, atlas, x, z,
				EclipseMath.MOON_CORE / EclipseMath.CORE_FRAC, 1.0F, alpha, "Eclipse moon halo");
		draw(poseStack, coreQuad, RenderPipelines.END_SKY, atlas, x, z,
				EclipseMath.MOON_CORE, brightness, alpha, "Eclipse moon");

		poseStack.popPose();
	}

	/** Rebuilds the quads if the atlas has been re-stitched since they were baked. */
	private static void prepare(TextureAtlas atlas) {
		TextureAtlasSprite halo = atlas.getSprite(HALO_SPRITE);
		TextureAtlasSprite face = atlas.getSprite(FACE_SPRITE);
		if (halo == bakedHalo && face == bakedFace && haloQuad != null && coreQuad != null) {
			return;
		}

		close();
		bakedHalo = halo;
		bakedFace = face;

		haloQuad = buildQuad("Eclipse moon halo", DefaultVertexFormat.POSITION_TEX,
				halo.getU0(), halo.getV0(), halo.getU1(), halo.getV1());
		coreQuad = buildQuad("Eclipse moon core", DefaultVertexFormat.POSITION_TEX_COLOR,
				Mth.lerp(CORE_MIN, face.getU0(), face.getU1()), Mth.lerp(CORE_MIN, face.getV0(), face.getV1()),
				Mth.lerp(CORE_MAX, face.getU0(), face.getU1()), Mth.lerp(CORE_MAX, face.getV0(), face.getV1()));
	}

	private static GpuBuffer buildQuad(String name, VertexFormat format, float u0, float v0, float u1, float v1) {
		boolean coloured = format == DefaultVertexFormat.POSITION_TEX_COLOR;
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(4 * format.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, format);
			vertex(builder, -1.0F, -1.0F, u0, v0, coloured);
			vertex(builder, 1.0F, -1.0F, u1, v0, coloured);
			vertex(builder, 1.0F, 1.0F, u1, v1, coloured);
			vertex(builder, -1.0F, 1.0F, u0, v1, coloured);

			try (MeshData mesh = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
			}
		}
	}

	private static void vertex(BufferBuilder builder, float x, float z, float u, float v, boolean coloured) {
		VertexConsumer consumer = builder.addVertex(x, 0.0F, z).setUv(u, v);
		if (coloured) {
			// white, so the tint comes purely from the colour modulator
			consumer.setColor(-1);
		}
	}

	private static void draw(PoseStack poseStack, GpuBuffer vertices, RenderPipeline pipeline, TextureAtlas atlas,
	                         float offsetX, float offsetZ, float halfSize, float brightness, float alpha,
	                         String name) {
		Matrix4fStack modelView = RenderSystem.getModelViewStack();
		modelView.pushMatrix();
		modelView.mul(poseStack.last().pose());
		modelView.translate(offsetX, SKY_DISTANCE, offsetZ);
		modelView.scale(halfSize, 1.0F, halfSize);

		GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
				.writeTransform(modelView, new Vector4f(brightness, brightness, brightness, alpha),
						new Vector3f(), new Matrix4f());
		GpuTextureView colourTarget = Minecraft.getInstance().getMainRenderTarget().getColorTextureView();
		GpuTextureView depthTarget = Minecraft.getInstance().getMainRenderTarget().getDepthTextureView();
		RenderSystem.AutoStorageIndexBuffer quadIndices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
		GpuBuffer indices = quadIndices.getBuffer(6);

		try (RenderPass pass = RenderSystem.getDevice()
				.createCommandEncoder()
				.createRenderPass(() -> name, colourTarget, OptionalInt.empty(), depthTarget, OptionalDouble.empty())) {
			pass.setPipeline(pipeline);
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("DynamicTransforms", transforms);
			pass.bindTexture("Sampler0", atlas.getTextureView(), atlas.getSampler());
			pass.setVertexBuffer(0, vertices);
			pass.setIndexBuffer(indices, quadIndices.type());
			pass.drawIndexed(0, 0, 6, 1);
		}

		modelView.popMatrix();
	}

	private static void close() {
		if (haloQuad != null) {
			haloQuad.close();
			haloQuad = null;
		}
		if (coreQuad != null) {
			coreQuad.close();
			coreQuad = null;
		}
	}
}
