package com.example.cerdascermat.client.screen;

import com.example.cerdascermat.client.ClientQuizState;
import com.example.cerdascermat.client.ScreenRouter;
import com.example.cerdascermat.net.QuizPayloads.BuzzC2S;
import com.example.cerdascermat.net.QuizPayloads.SubmitAnswerC2S;
import com.example.cerdascermat.net.QuizPayloads.SubmitChoiceC2S;
import com.example.cerdascermat.quiz.QuizSession;
import com.example.cerdascermat.quiz.QuizSession.Kind;
import com.example.cerdascermat.quiz.QuizSession.Phase;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * Layar peserta. Isinya mengikuti jenis soal:
 * - Biasa: ketik jawaban lalu kirim.
 * - Pilihan ganda: tekan salah satu tombol A-D.
 * - Rebutan: tekan REBUT! (atau tombol di Meja Rebutan); yang pertama menekan boleh menjawab.
 */
public class AnswerScreen extends QuizScreen {
	/** Jawaban ketikan terakhir yang terkirim di ronde ini. */
	public static String lastSent = "";
	private static String draftAnswer = "";
	/** Pilihan terakhir di soal pilihan ganda (0 = A), -1 = belum memilih. */
	private static int chosen = -1;

	private static final int CHOICE_TOP = 118;
	private static final int CHOICE_STEP = 24;

	private EditBox box;
	private Button sendBtn;
	private Button buzzBtn;
	private final List<Button> choiceBtns = new ArrayList<>();

	public AnswerScreen() {
		super("Cerdas Cermat");
	}

	/** Dipanggil saat pertanyaan baru dimulai. */
	public static void resetRound() {
		lastSent = "";
		draftAnswer = "";
		chosen = -1;
	}

	@Override
	protected boolean showsCountdown() { return true; }

	private boolean active() {
		Phase ph = ClientQuizState.phase();
		return ph == Phase.QUESTION || ph == Phase.JUDGING;
	}

	@Override
	protected void build() {
		int cx = width / 2;
		int oy = dy();
		UUID me = ScreenRouter.me(minecraft);
		Kind kind = ClientQuizState.kind();
		box = null;
		sendBtn = null;
		buzzBtn = null;
		choiceBtns.clear();

		addRenderableWidget(Button.builder(Component.literal("Tutup"), b -> onClose())
				.bounds(cx - 50, height - 28, 100, 20).build());
		if (!active()) return;

		switch (kind) {
			case NORMAL -> addTyped(130 + oy);
			case CHOICE -> {
				List<String> opts = ClientQuizState.options();
				int correct = ClientQuizState.correctIndex();
				for (int i = 0; i < opts.size(); i++) {
					final int index = i;
					String text = (char) ('A' + i) + ". " + font.plainSubstrByWidth(opts.get(i), 250);
					Component label = Component.literal((chosen == i ? "> " : "") + text);
					if (correct >= 0 && i == correct) label = Component.literal(text).withStyle(ChatFormatting.GREEN);
					else if (correct >= 0 && i == chosen) label = Component.literal(text).withStyle(ChatFormatting.RED);
					Button b = Button.builder(label, btn -> choose(index))
							.bounds(cx - 150, CHOICE_TOP + oy + i * CHOICE_STEP, 300, 20).build();
					choiceBtns.add(b);
					addRenderableWidget(b);
				}
			}
			case BUZZER -> {
				buzzBtn = Button.builder(Component.literal("REBUT!"),
						b -> ClientPlayNetworking.send(new BuzzC2S()))
						.bounds(cx - 100, 118 + oy, 200, 36).build();
				addRenderableWidget(buzzBtn);
				if (me != null && me.equals(ClientQuizState.focus()) && ClientQuizState.phase() == Phase.QUESTION) {
					addTyped(190 + oy);
				}
			}
		}
		refreshActive();
	}

	private void addTyped(int y) {
		int cx = width / 2;
		box = new EditBox(font, cx - 150, y, 300, 20, Component.literal("Jawaban"));
		box.setMaxLength(QuizSession.MAX_ANSWER_LEN);
		box.setHint(Component.literal("Ketik jawabanmu di sini..."));
		box.setValue(draftAnswer);
		box.setResponder(s -> draftAnswer = s);
		addRenderableWidget(box);
		setInitialFocus(box);

		sendBtn = Button.builder(Component.literal("Kirim Jawaban"), b -> submit())
				.bounds(cx - 75, y + 26, 150, 20).build();
		addRenderableWidget(sendBtn);
	}

	private void choose(int index) {
		if (ClientQuizState.phase() != Phase.QUESTION) return;
		ClientPlayNetworking.send(new SubmitChoiceC2S(index));
		chosen = index;
		rebuildWidgets(); // segarkan tanda ">" di tombol yang dipilih
	}

	/** Kirim jawaban ketikan; dipanggil tombol Kirim maupun tombol Enter. */
	public void submit() {
		if (box == null || ClientQuizState.phase() != Phase.QUESTION) return;
		Kind kind = ClientQuizState.kind();
		if (kind == Kind.CHOICE) return;
		if (kind == Kind.BUZZER && !ScreenRouter.me(minecraft).equals(ClientQuizState.focus())) return;
		String s = box.getValue().strip();
		if (s.isEmpty()) return;
		ClientPlayNetworking.send(new SubmitAnswerC2S(s));
		lastSent = s;
	}

	private void refreshActive() {
		boolean open = ClientQuizState.phase() == Phase.QUESTION;
		UUID me = ScreenRouter.me(minecraft);
		if (sendBtn != null) sendBtn.active = open;
		if (box != null) box.setEditable(open);
		for (Button b : choiceBtns) b.active = open;
		if (buzzBtn != null) {
			buzzBtn.active = open && !ClientQuizState.hasFocus() && !ClientQuizState.isLockedOut(me);
		}
	}

	@Override
	public void tick() {
		super.tick();
		refreshActive();
	}

	@Override
	protected void drawContent(GuiGraphics g, int mouseX, int mouseY) {
		int cx = width / 2;
		int oy = dy();
		Phase ph = ClientQuizState.phase();
		Kind kind = ClientQuizState.kind();
		UUID me = ScreenRouter.me(minecraft);

		if (!active()) {
			g.drawCenteredString(font, "Menunggu pertanyaan berikutnya...", cx, 76 + oy, GRAY);
		} else {
			g.drawCenteredString(font, "Pertanyaan (" + ClientQuizState.kindLabel() + "):", cx, 64 + oy, GRAY);
			drawWrapped(g, ClientQuizState.question(), cx - 180, 76 + oy, 360, GOLD);
		}

		String status = "";
		int color = GRAY;
		int statusY = 186 + oy;

		if (active()) {
			switch (kind) {
				case NORMAL -> {
					if (ph == Phase.QUESTION) {
						status = lastSent.isEmpty() ? "Belum menjawab" : "Terkirim: " + lastSent;
						color = lastSent.isEmpty() ? RED : GREEN;
					} else {
						status = "Waktu habis! Menunggu penilaian host...";
						color = GOLD;
					}
				}
				case CHOICE -> {
					statusY = CHOICE_TOP + oy + ClientQuizState.options().size() * CHOICE_STEP + 4;
					int correct = ClientQuizState.correctIndex();
					if (ph == Phase.QUESTION) {
						status = chosen < 0 ? "Belum memilih" : "Pilihanmu: " + (char) ('A' + chosen) + " (boleh diganti)";
						color = chosen < 0 ? RED : GREEN;
					} else if (chosen < 0) {
						status = "Kamu tidak menjawab. Jawaban benar: " + (char) ('A' + correct);
						color = GRAY;
					} else if (chosen == correct) {
						status = "BENAR! Jawaban: " + (char) ('A' + correct);
						color = GREEN;
					} else {
						status = "Salah. Jawaban benar: " + (char) ('A' + correct);
						color = RED;
					}
				}
				case BUZZER -> {
					statusY = 160 + oy;
					if (ph == Phase.JUDGING) {
						status = ClientQuizState.hasFocus()
								? "Pemenang: " + ClientQuizState.nameOf(ClientQuizState.focus())
								: "Tidak ada yang menjawab benar.";
						color = ClientQuizState.hasFocus() ? GOLD : GRAY;
					} else if (me != null && me.equals(ClientQuizState.focus())) {
						status = "Kamu yang menjawab! Ketik jawaban (opsional), host akan menilai.";
						color = GREEN;
					} else if (ClientQuizState.hasFocus()) {
						status = ClientQuizState.nameOf(ClientQuizState.focus()) + " sedang menjawab...";
						color = GOLD;
					} else if (ClientQuizState.isLockedOut(me)) {
						status = "Kamu terkunci di soal ini (jawabanmu salah).";
						color = RED;
					} else {
						status = "Tekan REBUT! atau tombol di Meja Rebutan.";
						color = WHITE;
					}
				}
			}
		}
		if (!status.isEmpty()) g.drawCenteredString(font, font.plainSubstrByWidth(status, 390), cx, statusY, color);

		g.drawCenteredString(font, "Skor kamu: " + ClientQuizState.scoreOf(me), cx, height - 44, WHITE);
	}
}
