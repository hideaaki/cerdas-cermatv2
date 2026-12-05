package com.example.cerdascermat.client.screen;

import com.example.cerdascermat.client.ClientQuizState;
import com.example.cerdascermat.client.ScreenRouter;
import com.example.cerdascermat.net.QuizPayloads.PlayerEntry;
import com.example.cerdascermat.net.QuizPayloads.SetHostC2S;
import com.example.cerdascermat.net.QuizPayloads.ToggleParticipantC2S;
import com.example.cerdascermat.quiz.QuizSession.Phase;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Layar F7: pilih host dan peserta dari pemain yang online. */
public class ManageScreen extends QuizScreen {
	private static final int ROW = 24;
	private int page;

	public ManageScreen() {
		super("Cerdas Cermat - Pengaturan");
	}

	private int top() {
		return 62 + dy();
	}

	private int pageSize() {
		return Math.max(1, (height - top() - 44) / ROW);
	}

	@Override
	protected void build() {
		int cx = width / 2;
		UUID me = ScreenRouter.me(minecraft);
		boolean canManage = !ClientQuizState.hasHost() || ClientQuizState.isHost(me);
		Phase ph = ClientQuizState.phase();
		boolean lobbyLike = ph == Phase.IDLE || ph == Phase.LOBBY;

		List<PlayerEntry> ps = ClientQuizState.players();
		int size = pageSize();
		int pages = Math.max(1, (ps.size() + size - 1) / size);
		page = Math.max(0, Math.min(page, pages - 1));

		for (int i = 0; i < size && page * size + i < ps.size(); i++) {
			PlayerEntry e = ps.get(page * size + i);
			int y = top() + i * ROW;
			boolean isHost = ClientQuizState.isHost(e.id());

			Button hostBtn = Button.builder(Component.literal(isHost ? "Host" : "Jadikan Host"),
					b -> ClientPlayNetworking.send(new SetHostC2S(e.id())))
					.bounds(cx - 10, y, 95, 20).build();
			hostBtn.active = canManage && lobbyLike && !isHost;
			addRenderableWidget(hostBtn);

			Button partBtn = Button.builder(Component.literal(e.participant() ? "Keluarkan" : "Jadikan Peserta"),
					b -> ClientPlayNetworking.send(new ToggleParticipantC2S(e.id())))
					.bounds(cx + 90, y, 105, 20).build();
			partBtn.active = canManage && ClientQuizState.hasHost() && ph == Phase.LOBBY && !isHost;
			addRenderableWidget(partBtn);
		}

		int by = height - 28;
		Button prev = Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); })
				.bounds(cx - 195, by, 30, 20).build();
		prev.active = page > 0;
		addRenderableWidget(prev);

		Button next = Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); })
				.bounds(cx - 160, by, 30, 20).build();
		next.active = page < pages - 1;
		addRenderableWidget(next);

		Button hostPanel = Button.builder(Component.literal("Panel Host"),
				b -> minecraft.setScreen(new HostScreen()))
				.bounds(cx - 120, by, 110, 20).build();
		hostPanel.active = ClientQuizState.isHost(me);
		addRenderableWidget(hostPanel);

		addRenderableWidget(Button.builder(Component.literal("Tutup"), b -> onClose())
				.bounds(cx + 0, by, 110, 20).build());
	}

	@Override
	protected void drawContent(GuiGraphics g, int mouseX, int mouseY) {
		int cx = width / 2;
		int oy = dy();
		g.drawCenteredString(font, "Cerdas Cermat - Pengaturan (F7)", cx, 10 + oy, WHITE);

		String host = ClientQuizState.hasHost() ? ClientQuizState.nameOf(ClientQuizState.host()) : "(belum ada)";
		long parts = ClientQuizState.players().stream().filter(PlayerEntry::participant).count();
		g.drawCenteredString(font, "Host: " + host + "   Peserta: " + parts + "   Fase: " + ClientQuizState.phaseLabel(),
				cx, 26 + oy, GOLD);
		g.drawCenteredString(font, "Host ditunjuk oleh OP server (atau siapa saja bila tidak ada OP online). Setelah itu host yang mengatur.",
				cx, 40 + oy, GRAY);

		List<PlayerEntry> ps = ClientQuizState.players();
		int size = pageSize();
		for (int i = 0; i < size && page * size + i < ps.size(); i++) {
			PlayerEntry e = ps.get(page * size + i);
			int color = ClientQuizState.isHost(e.id()) ? GOLD : e.participant() ? GREEN : WHITE;
			String label = e.name() + (e.participant() ? "  (skor " + e.score() + ")" : "");
			g.drawString(font, font.plainSubstrByWidth(label, 175), cx - 205, top() + i * ROW + 6, color);
		}
	}
}
