package com.example.cerdascermat.client.screen;

import com.example.cerdascermat.client.ClientQuizState;
import com.example.cerdascermat.client.fx.Effects;
import com.example.cerdascermat.client.fx.Sfx;
import com.example.cerdascermat.client.hud.ScoreStrip;
import com.example.cerdascermat.quiz.QuizSession.Phase;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Dasar semua layar kuis: countdown menegangkan (angka berdenyut, tint merah, bar waktu,
 * layar bergetar, suara detak) dan lapisan efek konfeti/tomat.
 */
public abstract class QuizScreen extends Screen {
	private static final Random RNG = new Random();
	protected static final int WHITE = 0xFFFFFFFF;
	protected static final int GRAY = 0xFFAAAAAA;
	protected static final int GOLD = 0xFFFFD93D;
	protected static final int GREEN = 0xFF4DFF88;
	protected static final int RED = 0xFFFF5555;
	protected static final int LINE = 10;

	private int seenVersion = -1;
	private int lastSecond = Integer.MIN_VALUE;

	protected QuizScreen(String title) {
		super(Component.literal(title));
	}

	/** Susun widget. Dipanggil saat layar dibuka dan saat status berubah. */
	protected abstract void build();

	/** Gambar teks / info tambahan di atas widget. */
	protected abstract void drawContent(GuiGraphics g, int mouseX, int mouseY);

	/** Geser ke bawah untuk isi layar yang menempel di atas, supaya tidak menimpa papan skor. */
	protected int dy() {
		return ScoreStrip.visible() ? ScoreStrip.HEIGHT : 0;
	}

	protected boolean rebuildOnChange() { return true; }
	protected boolean showsCountdown() { return false; }

	@Override
	protected void init() {
		seenVersion = ClientQuizState.version();
		build();
	}

	@Override
	public boolean isPauseScreen() {
		return false; // jangan pause dunia singleplayer / LAN
	}

	@Override
	public void tick() {
		super.tick();
		if (rebuildOnChange() && ClientQuizState.version() != seenVersion) {
			rebuildWidgets();
			return;
		}
		if (showsCountdown()) tickCountdownSound();
	}

	private void tickCountdownSound() {
		if (ClientQuizState.phase() != Phase.QUESTION) {
			lastSecond = Integer.MIN_VALUE;
			return;
		}
		int sec = (int) Math.ceil(ClientQuizState.remainingMillis() / 1000.0);
		if (sec == lastSecond) return;
		lastSecond = sec;
		if (sec > 0) Sfx.tick(sec);
		else Sfx.timeUp();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		boolean counting = showsCountdown() && ClientQuizState.phase() == Phase.QUESTION;
		long rem = ClientQuizState.remainingMillis();

		g.pose().pushMatrix();
		if (counting && rem <= 3000) {
			// Layar bergetar, makin kuat mendekati nol
			float amp = 1.5f + (3000 - rem) / 1000f * 1.2f;
			g.pose().translate((RNG.nextFloat() - 0.5f) * amp * 2f, (RNG.nextFloat() - 0.5f) * amp * 2f);
		}
		super.render(g, mouseX, mouseY, partialTick);
		drawContent(g, mouseX, mouseY);
		if (counting) drawCountdown(g, rem);
		ScoreStrip.render(g, font, width);
		g.pose().popMatrix();

		Effects.render(g, width, height, font);
	}

	private void drawCountdown(GuiGraphics g, long remMs) {
		long totalMs = Math.max(1L, ClientQuizState.totalTicks() * 50L);
		double remSec = remMs / 1000.0;
		int shown = (int) Math.ceil(remSec);
		double frac = remSec - Math.floor(remSec); // 1 -> 0 di dalam tiap detik
		boolean urgent = remSec <= 3;
		boolean warn = remSec <= 10;
		int color = urgent ? 0xFFFF3333 : warn ? 0xFFFFAA00 : WHITE;
		float pulse = (float) (1.0 + (urgent ? 0.4 : warn ? 0.25 : 0.1) * frac);

		if (warn) {
			int a = (int) ((urgent ? 0x50 : 0x20) * (0.4 + 0.6 * frac));
			g.fill(0, 0, width, height, (a << 24) | 0xFF0000);
		}

		int oy = dy();
		int barW = width - 40;
		int filled = (int) (barW * Math.min(1.0, remMs / (double) totalMs));
		g.fill(20, 8 + oy, 20 + barW, 14 + oy, 0x80000000);
		g.fill(20, 8 + oy, 20 + filled, 14 + oy, color);

		g.pose().pushMatrix();
		g.pose().translate(width / 2f, 34f + oy);
		g.pose().scale(5f * pulse, 5f * pulse);
		g.drawCenteredString(font, String.valueOf(shown), 0, -4, color);
		g.pose().popMatrix();
	}

	/** Gambar teks dengan pembungkus baris. @return tinggi total (px). */
	protected int drawWrapped(GuiGraphics g, String text, int x, int y, int maxWidth, int color) {
		List<FormattedCharSequence> lines = font.split(Component.literal(text), maxWidth);
		int yy = y;
		for (FormattedCharSequence line : lines) {
			g.drawString(font, line, x, yy, color);
			yy += LINE;
		}
		return yy - y;
	}
}
