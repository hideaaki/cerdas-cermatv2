package com.example.cerdascermat.client.hud;

import com.example.cerdascermat.client.ClientQuizState;
import com.example.cerdascermat.net.QuizPayloads.PlayerEntry;
import com.example.cerdascermat.quiz.QuizSession.Phase;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Papan skor di tengah-atas layar: kartu per peserta berisi kepala pemain, nama, dan skor, urut dari
 * skor tertinggi. Tampil sejak pertanyaan pertama dimulai dan hilang saat kuis diakhiri.
 */
public final class ScoreStrip {
	private ScoreStrip() {}

	/** Tinggi total strip termasuk jarak atas; layar kuis menggeser isinya sebesar ini. */
	public static final int HEIGHT = 30;

	private static final int CARD_W = 82;
	private static final int CARD_H = 22;
	private static final int GAP = 4;
	private static final int TOP = 3;
	private static final int HEAD = 16;

	private static final int GOLD = 0xFFFFD93D;
	private static final int SILVER = 0xFFC0C0C0;
	private static final int BRONZE = 0xFFCD7F32;
	private static final int OUTLINE = 0xFF555555;

	/** Muncul selama kuis sedang berjalan (sudah ada pertanyaan pertama), hilang saat selesai / dibatalkan. */
	public static boolean visible() {
		Phase ph = ClientQuizState.phase();
		return ClientQuizState.round() > 0
				&& (ph == Phase.LOBBY || ph == Phase.QUESTION || ph == Phase.JUDGING)
				&& !ClientQuizState.participantEntries().isEmpty();
	}

	public static void render(GuiGraphics g, Font font, int screenWidth) {
		if (!visible()) return;
		List<PlayerEntry> ranking = ClientQuizState.ranking();

		int maxCards = Math.max(1, (screenWidth - 16) / (CARD_W + GAP));
		boolean overflow = ranking.size() > maxCards;
		int shown = overflow ? Math.max(1, maxCards - 1) : ranking.size();
		int extraW = overflow ? 30 : 0;
		int total = shown * (CARD_W + GAP) - GAP + (overflow ? GAP + extraW : 0);
		int left = (screenWidth - total) / 2;

		Minecraft mc = Minecraft.getInstance();
		UUID me = mc.player == null ? null : mc.player.getUUID();

		if (left >= 56) {
			g.drawString(font, "Soal " + ClientQuizState.round(), 6, TOP + 7, 0xFFAAAAAA);
		}

		int rank = 1;
		for (int i = 0; i < shown; i++) {
			PlayerEntry e = ranking.get(i);
			if (i > 0 && e.score() != ranking.get(i - 1).score()) rank = i + 1; // skor sama = peringkat sama
			int x = left + i * (CARD_W + GAP);

			int border = rank == 1 ? GOLD : rank == 2 ? SILVER : rank == 3 ? BRONZE : OUTLINE;
			g.fill(x - 1, TOP - 1, x + CARD_W + 1, TOP + CARD_H + 1, border);
			g.fill(x, TOP, x + CARD_W, TOP + CARD_H, 0xCC101018);

			drawHead(g, mc, e.id(), x + 3, TOP + 3);

			int nameColor = e.id().equals(me) ? 0xFF4DFF88 : 0xFFFFFFFF;
			g.drawString(font, font.plainSubstrByWidth(e.name(), CARD_W - HEAD - 10), x + HEAD + 7, TOP + 3, nameColor);
			g.drawString(font, e.score() + " poin", x + HEAD + 7, TOP + 12, GOLD);
		}

		if (overflow) {
			int x = left + shown * (CARD_W + GAP);
			g.fill(x, TOP, x + extraW, TOP + CARD_H, 0xCC101018);
			g.drawCenteredString(font, "+" + (ranking.size() - shown), x + extraW / 2, TOP + 7, 0xFFAAAAAA);
		}
	}

	private static void drawHead(GuiGraphics g, Minecraft mc, UUID id, int x, int y) {
		ClientPacketListener connection = mc.getConnection();
		PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
		PlayerSkin skin = info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
		PlayerFaceRenderer.draw(g, skin, x, y, HEAD);
	}
}
