package com.example.cerdascermat.client.screen;

import com.example.cerdascermat.client.ClientQuizState;
import com.example.cerdascermat.client.ScreenRouter;
import com.example.cerdascermat.net.QuizPayloads.NewQuizC2S;
import com.example.cerdascermat.net.QuizPayloads.PlayerEntry;
import com.example.cerdascermat.quiz.QuizSession.Phase;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Papan skor akhir: peringkat peserta, juara 1 sampai 3 diberi warna emas, perak, perunggu. */
public class ScoreboardScreen extends QuizScreen {
	private static final int TOP = 58;
	private static final int ROW = 20;
	private static final int SILVER = 0xFFC0C0C0;
	private static final int BRONZE = 0xFFCD7F32;

	public ScoreboardScreen() {
		super("Papan Skor");
	}

	private int maxRows() {
		return Math.max(1, (height - TOP - 44) / ROW);
	}

	@Override
	protected void build() {
		int cx = width / 2;
		int by = height - 28;

		Button again = Button.builder(Component.literal("Kuis Baru"),
				b -> ClientPlayNetworking.send(new NewQuizC2S()))
				.bounds(cx + 5, by, 150, 20).build();
		again.active = ClientQuizState.isHost(ScreenRouter.me(minecraft)) && ClientQuizState.phase() == Phase.FINISHED;
		addRenderableWidget(again);

		addRenderableWidget(Button.builder(Component.literal("Tutup"), b -> onClose())
				.bounds(cx - 155, by, 150, 20).build());
	}

	@Override
	protected void drawContent(GuiGraphics g, int mouseX, int mouseY) {
		int cx = width / 2;
		g.drawCenteredString(font, "PAPAN SKOR", cx, 12, GOLD);

		List<PlayerEntry> ranking = ClientQuizState.ranking();
		if (ranking.isEmpty()) {
			g.drawCenteredString(font, "Belum ada peserta.", cx, 40, GRAY);
			return;
		}
		g.drawCenteredString(font, "Host: " + ClientQuizState.nameOf(ClientQuizState.host()), cx, 30, GRAY);

		int max = maxRows();
		int rank = 1;
		for (int i = 0; i < ranking.size() && i < max; i++) {
			PlayerEntry e = ranking.get(i);
			if (i > 0 && e.score() != ranking.get(i - 1).score()) rank = i + 1; // skor sama = peringkat sama
			int color = rank == 1 ? GOLD : rank == 2 ? SILVER : rank == 3 ? BRONZE : WHITE;
			String line = rank + ".  " + e.name() + "  -  " + e.score() + " poin";
			g.drawCenteredString(font, font.plainSubstrByWidth(line, 330), cx, TOP + i * ROW, color);
		}
		if (ranking.size() > max) {
			g.drawCenteredString(font, "+" + (ranking.size() - max) + " peserta lagi", cx, TOP + max * ROW, GRAY);
		}
	}
}
