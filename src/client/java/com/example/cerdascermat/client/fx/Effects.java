package com.example.cerdascermat.client.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Efek visual 2D yang digambar di atas layar kuis, tanpa tekstur:
 * konfeti (jawaban benar) dan lemparan tomat (jawaban salah) dibuat dari kotak dan lingkaran sederhana.
 * Posisi memakai koordinat relatif layar (0..1) supaya cocok di ukuran GUI apa pun.
 */
public final class Effects {
	private Effects() {}

	private static final Random RNG = new Random();
	private static final long CONFETTI_LIFE_MS = 4500;
	private static final long FLIGHT_MS = 450;
	private static final long TOMATO_LIFE_MS = 3200;
	private static final long BANNER_MS = 2600;
	private static final int[] COLORS = {
			0xFF4D4D, 0xFFD93D, 0x4DFF88, 0x4DB8FF, 0xD94DFF, 0xFF9A3D
	};

	private static final class Piece {
		float x0, y0, vx, vy, gravity, phase;
		int color, size;
		long born;
	}

	private static final class Tomato {
		long born;
		float fromX, toX, toY;
		boolean thrownSound, hitSound;
		float[] blobDx = new float[5], blobDy = new float[5], blobR = new float[5];
		int[] dripX = new int[4], dripLen = new int[4];
	}

	private static final List<Piece> pieces = new ArrayList<>();
	private static final List<Tomato> tomatoes = new ArrayList<>();
	private static String bannerText;
	private static String bannerSub = "";
	private static int bannerColor;
	private static long bannerBorn;

	// ---------------- pemicu ----------------

	/**
	 * Dipanggil saat ada hasil penilaian. {@code mine} = nilai itu untuk pemain lokal.
	 * {@code group} = banyak hasil keluar sekaligus (pilihan ganda): hanya pemain yang bersangkutan melihat efeknya.
	 */
	public static void verdict(boolean correct, boolean mine, String name, boolean group) {
		if (group && !mine) return;
		long now = System.currentTimeMillis();
		if (correct) {
			confetti(now);
			banner("BENAR!", 0x4DFF88, name, now);
			Sfx.correct();
		} else {
			banner("SALAH!", 0xFF4D4D, name, now);
			if (mine) tomatoes(now);
			Sfx.wrong();
		}
	}

	/** Seseorang menekan tombol rebutan. */
	public static void buzz(String name, boolean mine) {
		banner(name + " REBUT!", 0xFF9A3D, mine ? "Jawab sekarang!" : "", System.currentTimeMillis());
		Sfx.buzz();
	}

	/** Perayaan akhir kuis (papan skor). */
	public static void celebrate() {
		long now = System.currentTimeMillis();
		confetti(now);
		banner("KUIS SELESAI!", 0xFFD93D, "", now);
		Sfx.correct();
	}

	private static void banner(String text, int color, String sub, long now) {
		bannerText = text;
		bannerColor = color;
		bannerSub = sub == null ? "" : sub;
		bannerBorn = now;
	}

	private static void confetti(long now) {
		// Dua kanon konfeti dari kiri-bawah dan kanan-bawah
		for (int side = 0; side < 2; side++) {
			for (int i = 0; i < 90; i++) {
				Piece p = new Piece();
				float dir = side == 0 ? 1f : -1f;
				p.x0 = side == 0 ? 0.02f : 0.98f;
				p.y0 = 1.0f;
				p.vx = dir * (0.15f + RNG.nextFloat() * 0.55f);
				p.vy = -(0.9f + RNG.nextFloat() * 0.9f);
				p.gravity = 1.3f;
				fill(p, now + RNG.nextInt(150));
			}
		}
		// Hujan konfeti dari atas
		for (int i = 0; i < 120; i++) {
			Piece p = new Piece();
			p.x0 = RNG.nextFloat();
			p.y0 = -0.1f - RNG.nextFloat() * 0.3f;
			p.vx = (RNG.nextFloat() - 0.5f) * 0.1f;
			p.vy = 0.15f + RNG.nextFloat() * 0.2f;
			p.gravity = 0.1f;
			fill(p, now + 200 + RNG.nextInt(700));
		}
	}

	private static void fill(Piece p, long born) {
		p.color = COLORS[RNG.nextInt(COLORS.length)];
		p.size = 3 + RNG.nextInt(4);
		p.phase = RNG.nextFloat() * 6.28f;
		p.born = born;
		pieces.add(p);
	}

	private static void tomatoes(long now) {
		for (int i = 0; i < 8; i++) {
			Tomato t = new Tomato();
			t.born = now + i * 170L;
			t.fromX = i % 2 == 0 ? -0.05f : 1.05f;
			t.toX = 0.25f + RNG.nextFloat() * 0.5f;
			t.toY = 0.2f + RNG.nextFloat() * 0.6f;
			for (int b = 0; b < 5; b++) {
				t.blobDx[b] = (RNG.nextFloat() - 0.5f) * 60f;
				t.blobDy[b] = (RNG.nextFloat() - 0.5f) * 50f;
				t.blobR[b] = 10f + RNG.nextFloat() * 16f;
			}
			for (int d = 0; d < 4; d++) {
				t.dripX[d] = (int) ((RNG.nextFloat() - 0.5f) * 44f);
				t.dripLen[d] = 20 + RNG.nextInt(50);
			}
			tomatoes.add(t);
		}
	}

	// ---------------- menggambar ----------------

	public static void render(GuiGraphics g, int w, int h, Font font) {
		long now = System.currentTimeMillis();

		pieces.removeIf(p -> now - p.born > CONFETTI_LIFE_MS);
		for (Piece p : pieces) {
			float t = (now - p.born) / 1000f;
			if (t < 0) continue;
			float x = (p.x0 + p.vx * t) * w + (float) Math.sin(t * 5f + p.phase) * 6f;
			float y = (p.y0 + p.vy * t + 0.5f * p.gravity * t * t) * h;
			float fade = Math.min(1f, (CONFETTI_LIFE_MS - (now - p.born)) / 700f);
			int a = (int) (255 * fade);
			if (a <= 0) continue;
			int xi = (int) x;
			int yi = (int) y;
			g.fill(xi, yi, xi + p.size, yi + p.size + 2, (a << 24) | p.color);
		}

		tomatoes.removeIf(t -> now - t.born > TOMATO_LIFE_MS);
		for (Tomato t : tomatoes) renderTomato(g, w, h, t, now);

		renderBanner(g, w, h, font, now);
	}

	private static void renderTomato(GuiGraphics g, int w, int h, Tomato t, long now) {
		long age = now - t.born;
		if (age < 0) return;
		if (!t.thrownSound) {
			t.thrownSound = true;
			Sfx.throwTomato();
		}
		int tx = (int) (t.toX * w);
		int ty = (int) (t.toY * h);

		if (age < FLIGHT_MS) {
			float p = age / (float) FLIGHT_MS;
			float x = lerp(t.fromX * w, tx, p);
			float y = lerp(0.9f * h, ty, p) - (float) Math.sin(Math.PI * p) * 0.25f * h;
			int r = 8 + (int) (10 * p);
			disc(g, (int) x, (int) y, r, 0xFFE03B2E);
			disc(g, (int) x - r / 3, (int) y - r / 3, Math.max(2, r / 3), 0xFFFF8A7A);
			g.fill((int) x - 2, (int) y - r - 3, (int) x + 3, (int) y - r + 2, 0xFF3FA535);
			return;
		}

		if (!t.hitSound) {
			t.hitSound = true;
			Sfx.splat();
		}
		long since = age - FLIGHT_MS;
		float grow = Math.min(1f, since / 180f);
		long left = TOMATO_LIFE_MS - age;
		float fade = left < 800 ? Math.max(0f, left / 800f) : 1f;
		int a = (int) (190 * fade);
		if (a <= 0) return;
		int splat = (a << 24) | 0xB01020;

		for (int b = 0; b < 5; b++) {
			disc(g, tx + (int) (t.blobDx[b] * grow), ty + (int) (t.blobDy[b] * grow),
					Math.max(1, (int) (t.blobR[b] * grow)), splat);
		}
		disc(g, tx, ty, Math.max(1, (int) (22 * grow)), splat);

		float dripGrow = Math.min(1f, since / 1200f);
		for (int d = 0; d < 4; d++) {
			int dx = tx + t.dripX[d];
			g.fill(dx, ty, dx + 3, ty + (int) (t.dripLen[d] * dripGrow), splat);
		}
	}

	private static void renderBanner(GuiGraphics g, int w, int h, Font font, long now) {
		if (bannerText == null) return;
		long age = now - bannerBorn;
		if (age > BANNER_MS) {
			bannerText = null;
			return;
		}
		float pop = age < 250 ? age / 250f : 1f;
		float scale = 4f * (0.6f + 0.4f * pop) + (float) Math.sin(age / 120.0) * 0.15f;
		int a = age > 2000 ? (int) (255 * (BANNER_MS - age) / 600f) : 255;
		a = Math.max(0, Math.min(255, a));
		int color = (a << 24) | bannerColor;
		float cy = h * 0.42f;

		g.pose().pushMatrix();
		g.pose().translate(w / 2f, cy);
		g.pose().scale(scale, scale);
		g.drawCenteredString(font, bannerText, 0, -4, color);
		g.pose().popMatrix();

		if (!bannerSub.isEmpty()) {
			g.drawCenteredString(font, bannerSub, w / 2, (int) cy + 30, color);
		}
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** Lingkaran penuh dari baris-baris fill (tanpa tekstur). */
	private static void disc(GuiGraphics g, int cx, int cy, int r, int argb) {
		for (int dy = -r; dy <= r; dy++) {
			int hw = (int) Math.sqrt((double) r * r - (double) dy * dy);
			g.fill(cx - hw, cy + dy, cx + hw, cy + dy + 1, argb);
		}
	}
}
