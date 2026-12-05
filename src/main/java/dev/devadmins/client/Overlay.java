package dev.devadmins.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Random;

/** HUD layer: the always-on slight darkening, the nightmare vignette and the glitch effects. */
public final class Overlay {
	public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || mc.player == null) {
			return;
		}
		int w = ctx.getScaledWindowWidth();
		int h = ctx.getScaledWindowHeight();
		float d = ClientState.darkness;

		// always: a very slight darkening, so even the daytime world feels a little wrong
		ctx.fill(0, 0, w, h, 0x16000000);
		vignette(ctx, w, h, 0.16f + 0.80f * d);
		if (d > 0.01f) {
			ctx.fill(0, 0, w, h, ((int) (d * 70.0f)) << 24);
		}

		if (ClientState.glitchTicks > 0) {
			glitch(ctx, mc, w, h);
		} else if (ClientState.screaming && ClientState.active && ClientState.tickCount % 7 == 0) {
			glitchSmall(ctx, mc, w, h, new Random(ClientState.tickCount));
		}
	}

	private static void vignette(DrawContext ctx, int w, int h, float maxAlpha) {
		int steps = 26;
		int bw = Math.max(1, (int) (w * 0.46f / steps));
		int bh = Math.max(1, (int) (h * 0.46f / steps));
		for (int i = 0; i < steps; i++) {
			float t = 1.0f - i / (float) steps;
			int a = (int) (Math.min(1.0f, maxAlpha) * 255.0f * t * t);
			if (a <= 0) {
				continue;
			}
			int col = a << 24;
			int x0 = i * bw;
			int y0 = i * bh;
			ctx.fill(x0, y0, w - x0, y0 + bh, col);
			ctx.fill(x0, h - y0 - bh, w - x0, h - y0, col);
			ctx.fill(x0, y0 + bh, x0 + bw, h - y0 - bh, col);
			ctx.fill(w - x0 - bw, y0 + bh, w - x0, h - y0 - bh, col);
		}
	}

	private static void glitch(DrawContext ctx, MinecraftClient mc, int w, int h) {
		Random r = new Random(ClientState.tickCount * 31L);
		switch (ClientState.glitchKind) {
			case 1 -> wipe(ctx, mc, w, h, r);
			case 2 -> {
				// hard flash: white / black frames
				boolean white = (ClientState.tickCount & 1L) == 0L;
				ctx.fill(0, 0, w, h, white ? 0xB8FFFFFF : 0xD0000000);
				glitchSmall(ctx, mc, w, h, r);
			}
			default -> glitchSmall(ctx, mc, w, h, r);
		}
	}

	private static void glitchSmall(DrawContext ctx, MinecraftClient mc, int w, int h, Random r) {
		int n = 8 + r.nextInt(8);
		for (int i = 0; i < n; i++) {
			int x = r.nextInt(w);
			int y = r.nextInt(h);
			int bw = 10 + r.nextInt(120);
			int bh = 2 + r.nextInt(14);
			int col = switch (r.nextInt(3)) {
				case 0 -> 0xC0F800F8;
				case 1 -> 0xD0000000;
				default -> 0xA000E0D0;
			};
			ctx.fill(x, y, Math.min(w, x + bw), Math.min(h, y + bh), col);
		}
		// unreadable glyphs
		for (int i = 0; i < 4; i++) {
			Text t = Text.literal("XXXXXXXXXX".substring(0, 3 + r.nextInt(8))).formatted(Formatting.OBFUSCATED);
			ctx.drawText(mc.textRenderer, t, r.nextInt(Math.max(1, w - 60)), r.nextInt(Math.max(1, h - 10)), 0xFFFFFFFF, false);
		}
	}

	/** "Missing texture" look: magenta / black checkerboard laid over the world. */
	private static void wipe(DrawContext ctx, MinecraftClient mc, int w, int h, Random r) {
		int cell = 24;
		int off = (int) ((ClientState.tickCount / 2L) % 2L) * cell;
		for (int y = -cell; y < h; y += cell) {
			for (int x = -cell; x < w; x += cell) {
				boolean odd = (((x + off) / cell) + (y / cell)) % 2 == 0;
				int col = odd ? 0x96F800F8 : 0xA0000000;
				ctx.fill(Math.max(0, x), Math.max(0, y), Math.min(w, x + cell), Math.min(h, y + cell), col);
			}
		}
		glitchSmall(ctx, mc, w, h, r);
	}

	private Overlay() {
	}
}
