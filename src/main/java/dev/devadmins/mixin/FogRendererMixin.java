package dev.devadmins.mixin;

import dev.devadmins.client.ClientState;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Real darkness: during a nightmare the fog collapses to about 4.5 blocks and turns black, so you only see
 * what is right next to you. This is not a post effect, it is the world itself ending a few blocks away.
 *
 * Argument order of the private method (taken from the 1.21.11 bytecode):
 * colour, environmentalStart, environmentalEnd, renderDistanceStart, renderDistanceEnd, skyEnd, cloudEnd.
 */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
	private static final String TARGET = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V";
	private static final float VISIBLE = 4.5f;

	@ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private Vector4f devadmins$color(Vector4f color) {
		float d = ClientState.darkness;
		if (d <= 0.001f) {
			return color;
		}
		float k = 1.0f - d;
		return new Vector4f(color.x * k, color.y * k, color.z * k, color.w);
	}

	@ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float devadmins$envStart(float v) {
		return near(v, 0.0f);
	}

	@ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float devadmins$envEnd(float v) {
		return near(v, VISIBLE);
	}

	@ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private float devadmins$renderStart(float v) {
		return near(v, 0.0f);
	}

	@ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float devadmins$renderEnd(float v) {
		return near(v, VISIBLE);
	}

	@ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 4)
	private float devadmins$skyEnd(float v) {
		return near(v, VISIBLE);
	}

	@ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 5)
	private float devadmins$cloudEnd(float v) {
		return near(v, VISIBLE);
	}

	private static float near(float original, float nightmare) {
		float d = ClientState.darkness;
		if (d <= 0.001f) {
			return original;
		}
		return original + (nightmare - original) * d;
	}
}
