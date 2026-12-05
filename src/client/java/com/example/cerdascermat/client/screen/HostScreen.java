package com.example.cerdascermat.client.screen;

import com.example.cerdascermat.client.ClientQuizState;
import com.example.cerdascermat.net.QuizPayloads.AnswerEntry;
import com.example.cerdascermat.net.QuizPayloads.EndQuestionC2S;
import com.example.cerdascermat.net.QuizPayloads.EndQuizC2S;
import com.example.cerdascermat.net.QuizPayloads.JudgeBuzzC2S;
import com.example.cerdascermat.net.QuizPayloads.JudgeC2S;
import com.example.cerdascermat.net.QuizPayloads.NextRoundC2S;
import com.example.cerdascermat.net.QuizPayloads.PlayerEntry;
import com.example.cerdascermat.net.QuizPayloads.StartQuestionC2S;
import com.example.cerdascermat.quiz.QuizSession;
import com.example.cerdascermat.quiz.QuizSession.Kind;
import com.example.cerdascermat.quiz.QuizSession.Phase;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Panel host: pilih jenis soal, tulis pertanyaan, pantau jawaban, dan nilai Benar / Salah. */
public class HostScreen extends QuizScreen {
	// Disimpan static supaya tidak hilang saat layar dibangun ulang / dibuka lagi.
	private static String draftQuestion = "";
	private static String draftSeconds = "30";
	private static int draftKind = 0; // urutan QuizSession.Kind
	private static final String[] draftOptions = {"", "", "", ""};
	private static int draftCorrect = 0;

	private static final int ROW = 22;
	private static final int BOTTOM_RESERVED = 62; // dua baris tombol di bawah

	private int page;
	private Button startBtn;

	public HostScreen() {
		super("Cerdas Cermat - Panel Host");
	}

	@Override
	protected boolean showsCountdown() { return true; }

	private static Kind draftKindEnum() {
		Kind[] all = Kind.values();
		return all[Math.max(0, Math.min(all.length - 1, draftKind))];
	}

	private static String kindName(Kind k) {
		return switch (k) {
			case NORMAL -> "Biasa";
			case CHOICE -> "Pilihan Ganda";
			case BUZZER -> "Rebutan";
		};
	}

	private static int parseSeconds() {
		try {
			int s = Integer.parseInt(draftSeconds.trim());
			return Math.max(QuizSession.MIN_SECONDS, Math.min(QuizSession.MAX_SECONDS, s));
		} catch (NumberFormatException e) {
			return 30;
		}
	}

	private static boolean optionsValid() {
		int filled = 0;
		for (String o : draftOptions) if (!o.isBlank()) filled++;
		return filled >= 2 && !draftOptions[draftCorrect].isBlank();
	}

	private void refreshStart() {
		if (startBtn == null) return;
		boolean ok = !draftQuestion.isBlank() && !ClientQuizState.participantEntries().isEmpty();
		if (draftKindEnum() == Kind.CHOICE) ok = ok && optionsValid();
		startBtn.active = ok;
	}

	// ---------- tata letak daftar peserta (QUESTION / JUDGING) ----------

	private int questionLines() {
		return Math.max(1, Math.min(4, font.split(Component.literal(ClientQuizState.question()), 360).size()));
	}

	/** Tinggi blok pilihan ganda di bawah pertanyaan. */
	private int optionsBlock() {
		return ClientQuizState.kind() == Kind.CHOICE ? ClientQuizState.options().size() * LINE + 4 : 0;
	}

	/** Rapat atas daftar peserta; menyesuaikan jumlah baris pertanyaan, pilihan, dan baris status rebutan. */
	private int rowsTop() {
		int extra = ClientQuizState.kind() == Kind.BUZZER ? 16 : 0;
		return dy() + Math.max(100, 72 + questionLines() * LINE + optionsBlock() + extra + 8);
	}

	private int rowsPerPage() {
		return Math.max(1, (height - BOTTOM_RESERVED - rowsTop()) / ROW);
	}

	@Override
	protected void build() {
		int cx = width / 2;
		int row2 = height - 28; // baris tombol bawah
		int row1 = height - 52; // baris tombol atas
		int oy = dy();
		Phase ph = ClientQuizState.phase();
		Kind kind = ClientQuizState.kind();
		startBtn = null;

		List<PlayerEntry> ps = ClientQuizState.participantEntries();
		int perPage = rowsPerPage();
		int pages = Math.max(1, (ps.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pages - 1));
		boolean lobby = ph == Phase.LOBBY || ph == Phase.IDLE;

		// Baris atas: paging + atur peserta + akhiri kuis
		Button prev = Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); })
				.bounds(cx - 205, row1, 30, 20).build();
		prev.active = page > 0 && !lobby;
		addRenderableWidget(prev);

		Button next = Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); })
				.bounds(cx - 170, row1, 30, 20).build();
		next.active = page < pages - 1 && !lobby;
		addRenderableWidget(next);

		Button manage = Button.builder(Component.literal("Atur Peserta"),
				b -> minecraft.setScreen(new ManageScreen())).bounds(cx - 135, row1, 100, 20).build();
		manage.active = lobby;
		addRenderableWidget(manage);

		addRenderableWidget(Button.builder(Component.literal("Akhiri Kuis"),
				b -> ClientPlayNetworking.send(new EndQuizC2S()))
				.bounds(cx - 30, row1, 100, 20).build());

		// Baris bawah: tutup + aksi utama sesuai fase
		addRenderableWidget(Button.builder(Component.literal("Tutup"), b -> onClose())
				.bounds(cx - 205, row2, 100, 20).build());

		if (lobby) {
			buildLobby(cx, oy, row2);
			return;
		}

		if (ph == Phase.QUESTION) {
			addRenderableWidget(Button.builder(Component.literal("Akhiri Sekarang"),
					b -> ClientPlayNetworking.send(new EndQuestionC2S()))
					.bounds(cx + 5, row2, 200, 20).build());
		} else { // JUDGING
			addRenderableWidget(Button.builder(Component.literal("Ronde Berikutnya"),
					b -> ClientPlayNetworking.send(new NextRoundC2S()))
					.bounds(cx + 5, row2, 200, 20).build());
		}

		// Tombol Benar / Salah per baris, hanya di baris yang memang perlu dinilai host
		int top = rowsTop();
		for (int i = 0; i < perPage && page * perPage + i < ps.size(); i++) {
			PlayerEntry e = ps.get(page * perPage + i);
			AnswerEntry a = ClientQuizState.answerOf(e.id());
			boolean needsJudge;
			boolean buzzJudge = false;
			if (kind == Kind.NORMAL) {
				needsJudge = ph == Phase.JUDGING && !(a != null && a.judged());
			} else if (kind == Kind.BUZZER) {
				buzzJudge = ph == Phase.QUESTION && e.id().equals(ClientQuizState.focus());
				needsJudge = buzzJudge;
			} else {
				needsJudge = false; // pilihan ganda dinilai otomatis oleh server
			}
			if (!needsJudge) continue;

			int y = top + i * ROW;
			final boolean viaBuzz = buzzJudge;
			addRenderableWidget(Button.builder(Component.literal("Benar"),
					b -> ClientPlayNetworking.send(viaBuzz ? new JudgeBuzzC2S(true) : new JudgeC2S(e.id(), true)))
					.bounds(cx + 85, y, 55, 20).build());
			addRenderableWidget(Button.builder(Component.literal("Salah"),
					b -> ClientPlayNetworking.send(viaBuzz ? new JudgeBuzzC2S(false) : new JudgeC2S(e.id(), false)))
					.bounds(cx + 145, y, 55, 20).build());
		}
	}

	private void buildLobby(int cx, int oy, int row2) {
		Kind kind = draftKindEnum();
		int y0 = 40 + oy;

		addRenderableWidget(Button.builder(Component.literal("Jenis: " + kindName(kind)),
				b -> { draftKind = (draftKind + 1) % Kind.values().length; rebuildWidgets(); })
				.bounds(cx - 150, y0, 130, 20).build());

		EditBox secs = new EditBox(font, cx + 28, y0, 44, 20, Component.literal("Detik"));
		secs.setMaxLength(3);
		secs.setFilter(s -> s.matches("\\d{0,3}"));
		secs.setValue(draftSeconds);
		secs.setResponder(s -> draftSeconds = s);
		addRenderableWidget(secs);

		if (kind == Kind.CHOICE) {
			addRenderableWidget(Button.builder(Component.literal("Kunci: " + (char) ('A' + draftCorrect)),
					b -> { draftCorrect = (draftCorrect + 1) % 4; rebuildWidgets(); })
					.bounds(cx + 78, y0, 72, 20).build());
		}

		startBtn = Button.builder(Component.literal("Mulai Pertanyaan"),
				b -> ClientPlayNetworking.send(new StartQuestionC2S(draftQuestion.strip(), parseSeconds(),
						draftKind, Arrays.asList(draftOptions), draftCorrect)))
				.bounds(cx + 5, row2, 200, 20).build();
		addRenderableWidget(startBtn);

		EditBox q = new EditBox(font, cx - 150, 78 + oy, 300, 20, Component.literal("Pertanyaan"));
		q.setMaxLength(QuizSession.MAX_QUESTION_LEN);
		q.setHint(Component.literal("Ketik pertanyaan di sini..."));
		q.setValue(draftQuestion);
		q.setResponder(s -> { draftQuestion = s; refreshStart(); });
		addRenderableWidget(q);
		setInitialFocus(q);

		if (kind == Kind.CHOICE) {
			for (int i = 0; i < 4; i++) {
				final int index = i;
				int x = (i % 2 == 0) ? cx - 138 : cx + 10;
				int y = 108 + oy + (i / 2) * 26;
				EditBox o = new EditBox(font, x, y, 134, 20, Component.literal("Pilihan " + (char) ('A' + i)));
				o.setMaxLength(QuizSession.MAX_OPTION_LEN);
				o.setHint(Component.literal("Pilihan " + (char) ('A' + i)));
				o.setValue(draftOptions[i]);
				o.setResponder(s -> { draftOptions[index] = s; refreshStart(); });
				addRenderableWidget(o);
			}
		}
		refreshStart();
	}

	@Override
	protected void drawContent(GuiGraphics g, int mouseX, int mouseY) {
		int cx = width / 2;
		int oy = dy();
		Phase ph = ClientQuizState.phase();

		if (ph == Phase.LOBBY || ph == Phase.IDLE) {
			Kind kind = draftKindEnum();
			g.drawCenteredString(font, "Panel Host", cx, 10 + oy, WHITE);
			long parts = ClientQuizState.participantEntries().size();
			g.drawCenteredString(font, "Peserta: " + parts + (parts == 0 ? "  (tambahkan dulu lewat Atur Peserta)" : ""),
					cx, 26 + oy, parts == 0 ? RED : GOLD);
			g.drawString(font, "Detik:", cx - 10, 46 + oy, GRAY);
			g.drawString(font, "Pertanyaan:", cx - 150, 68 + oy, GRAY);
			if (kind == Kind.CHOICE) {
				for (int i = 0; i < 4; i++) {
					int x = (i % 2 == 0) ? cx - 138 : cx + 10;
					int y = 108 + oy + (i / 2) * 26;
					g.drawString(font, String.valueOf((char) ('A' + i)), x - 10, y + 6, i == draftCorrect ? GREEN : GRAY);
				}
				g.drawCenteredString(font, "Huruf hijau = kunci jawaban (tombol Kunci mengganti)", cx, 164 + oy, GRAY);
			} else if (kind == Kind.BUZZER) {
				g.drawCenteredString(font, "Rebutan: peserta menekan tombol di Meja Rebutan (atau tombol REBUT! di layar).",
						cx, 108 + oy, GRAY);
				g.drawCenteredString(font, "Yang pertama menekan menjawab; kamu menilai Benar / Salah.", cx, 120 + oy, GRAY);
			} else {
				g.drawCenteredString(font, "Biasa: peserta mengetik jawaban, kamu menilai Benar / Salah.", cx, 108 + oy, GRAY);
			}
			return;
		}

		// QUESTION / JUDGING
		Kind kind = ClientQuizState.kind();
		int y = 72 + oy;
		g.drawString(font, "[" + ClientQuizState.kindLabel() + "]", cx - 180, y - 12, GRAY);
		int h = drawWrapped(g, ClientQuizState.question(), cx - 180, y, 360, GOLD);
		if (ph == Phase.JUDGING) {
			g.drawCenteredString(font, "Waktu habis / soal selesai.", cx, 10 + oy, WHITE);
		}

		if (kind == Kind.CHOICE) {
			List<String> opts = ClientQuizState.options();
			int correct = ClientQuizState.correctIndex();
			for (int i = 0; i < opts.size(); i++) {
				int color = (ph == Phase.JUDGING && i == correct) ? GREEN : WHITE;
				g.drawString(font, font.plainSubstrByWidth((char) ('A' + i) + ". " + opts.get(i), 360),
						cx - 180, y + h + 2 + i * LINE, color);
			}
		}

		int top = rowsTop();
		if (kind == Kind.BUZZER) {
			String status;
			int color;
			if (ph == Phase.JUDGING) {
				status = ClientQuizState.hasFocus()
						? "Pemenang: " + ClientQuizState.nameOf(ClientQuizState.focus())
						: "Tidak ada yang menjawab benar.";
				color = ClientQuizState.hasFocus() ? GREEN : GRAY;
			} else if (ClientQuizState.hasFocus()) {
				status = ClientQuizState.nameOf(ClientQuizState.focus()) + " menekan tombol! Nilai jawabannya:";
				color = GOLD;
			} else {
				status = "Tombol rebutan terbuka, menunggu yang menekan...";
				color = WHITE;
			}
			g.drawString(font, status, cx - 180, top - 16, color);
		}

		List<PlayerEntry> ps = ClientQuizState.participantEntries();
		int perPage = rowsPerPage();
		int pages = Math.max(1, (ps.size() + perPage - 1) / perPage);
		for (int i = 0; i < perPage && page * perPage + i < ps.size(); i++) {
			PlayerEntry e = ps.get(page * perPage + i);
			AnswerEntry a = ClientQuizState.answerOf(e.id());
			String text;
			int color;
			boolean hasButtons = false;

			if (kind == Kind.CHOICE) {
				String letter = a != null ? a.answer() : "";
				if (letter.isEmpty()) {
					text = "(belum memilih)";
					color = ph == Phase.JUDGING ? GRAY : RED;
				} else if (ph == Phase.JUDGING) {
					boolean ok = ClientQuizState.correctIndex() >= 0
							&& letter.charAt(0) - 'A' == ClientQuizState.correctIndex();
					text = letter + (ok ? "  - benar" : "  - salah");
					color = ok ? GREEN : RED;
				} else {
					text = letter;
					color = WHITE;
				}
			} else if (kind == Kind.BUZZER) {
				boolean focus = e.id().equals(ClientQuizState.focus());
				if (focus && ph == Phase.QUESTION) {
					String typed = a != null ? a.answer() : "";
					text = ">> MENJAWAB" + (typed.isEmpty() ? "" : ": " + typed);
					color = GOLD;
					hasButtons = true;
				} else if (focus) {
					text = "PEMENANG";
					color = GREEN;
				} else if (ClientQuizState.isLockedOut(e.id())) {
					text = "(terkunci)";
					color = RED;
				} else {
					text = "";
					color = GRAY;
				}
			} else { // NORMAL
				boolean has = a != null && !a.answer().isEmpty();
				text = has ? a.answer() : "(belum menjawab)";
				color = a != null && a.judged() ? GRAY : has ? WHITE : RED;
				hasButtons = ph == Phase.JUDGING && !(a != null && a.judged());
			}

			String line = text.isEmpty() ? e.name() : e.name() + ": " + text;
			g.drawString(font, font.plainSubstrByWidth(line, hasButtons ? 270 : 360),
					cx - 180, top + i * ROW + 6, color);
		}
		if (pages > 1) {
			g.drawString(font, "Halaman " + (page + 1) + "/" + pages, cx + 80, height - 46, GRAY);
		}
	}
}
