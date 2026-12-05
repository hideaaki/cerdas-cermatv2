package com.example.cerdascermat.client;

import com.example.cerdascermat.net.QuizPayloads.AnswerEntry;
import com.example.cerdascermat.net.QuizPayloads.HostAnswersS2C;
import com.example.cerdascermat.net.QuizPayloads.PlayerEntry;
import com.example.cerdascermat.net.QuizPayloads.QuestionInfo;
import com.example.cerdascermat.net.QuizPayloads.SessionSyncS2C;
import com.example.cerdascermat.quiz.QuizSession;
import com.example.cerdascermat.quiz.QuizSession.Kind;
import com.example.cerdascermat.quiz.QuizSession.Phase;
import java.util.List;
import java.util.UUID;

/**
 * Salinan status kuis di sisi client (hanya untuk ditampilkan, bukan sumber kebenaran).
 * Semua akses terjadi di client thread, jadi tidak perlu sinkronisasi.
 * {@link #version()} naik hanya kalau ada perubahan struktur (bukan sekadar sisa waktu),
 * supaya layar tidak membangun ulang widget tanpa alasan.
 */
public final class ClientQuizState {
	private ClientQuizState() {}

	private static UUID host = QuizSession.NONE;
	private static Phase phase = Phase.IDLE;
	private static int round;
	private static QuestionInfo info = QuestionInfo.EMPTY;
	private static int totalTicks;
	private static long endMillis;
	private static List<PlayerEntry> players = List.of();
	private static List<AnswerEntry> answers = List.of();
	private static int version;
	/** Pemain yang baru saja menekan tombol rebutan dan efeknya belum diputar. */
	private static UUID pendingBuzz;

	/** @return fase sebelumnya, untuk mendeteksi perpindahan fase. */
	public static Phase apply(SessionSyncS2C p) {
		Phase prev = phase;
		Phase[] all = Phase.values();
		Phase next = p.phase() >= 0 && p.phase() < all.length ? all[p.phase()] : Phase.IDLE;

		boolean changed = !host.equals(p.host())
				|| prev != next
				|| round != p.round()
				|| !info.equals(p.info())
				|| totalTicks != p.totalTicks()
				|| !players.equals(p.players());

		UUID newFocus = p.info().focus();
		if (next == Phase.QUESTION && p.info().kind() == Kind.BUZZER.ordinal()
				&& !QuizSession.NONE.equals(newFocus) && !newFocus.equals(info.focus())) {
			pendingBuzz = newFocus;
		}

		host = p.host();
		phase = next;
		round = p.round();
		info = p.info();
		totalTicks = p.totalTicks();
		players = List.copyOf(p.players());
		endMillis = System.currentTimeMillis() + p.remainingTicks() * 50L;
		if (next != Phase.QUESTION && next != Phase.JUDGING && !answers.isEmpty()) {
			answers = List.of();
			changed = true;
		}
		if (changed) version++;
		return prev;
	}

	public static void applyAnswers(HostAnswersS2C p) {
		if (!answers.equals(p.answers())) {
			answers = List.copyOf(p.answers());
			version++;
		}
	}

	public static void clear() {
		host = QuizSession.NONE;
		phase = Phase.IDLE;
		round = 0;
		info = QuestionInfo.EMPTY;
		totalTicks = 0;
		endMillis = 0;
		players = List.of();
		answers = List.of();
		pendingBuzz = null;
		version++;
	}

	/** Ambil (sekali) pemain yang baru menekan tombol rebutan, atau null. */
	public static UUID consumeBuzz() {
		UUID b = pendingBuzz;
		pendingBuzz = null;
		return b;
	}

	public static boolean hasHost() { return !QuizSession.NONE.equals(host); }
	public static boolean isHost(UUID id) { return id != null && hasHost() && host.equals(id); }
	public static boolean isParticipant(UUID id) {
		for (PlayerEntry e : players) if (e.participant() && e.id().equals(id)) return true;
		return false;
	}

	public static UUID host() { return host; }
	public static Phase phase() { return phase; }
	public static String question() { return info.text(); }
	public static int totalTicks() { return totalTicks; }
	public static int round() { return round; }
	public static List<PlayerEntry> players() { return players; }
	public static List<AnswerEntry> answers() { return answers; }
	public static int version() { return version; }

	// ----- jenis soal -----
	public static Kind kind() {
		Kind[] all = Kind.values();
		return info.kind() >= 0 && info.kind() < all.length ? all[info.kind()] : Kind.NORMAL;
	}
	public static List<String> options() { return info.options(); }
	/** Indeks kunci pilihan ganda (0 = A), atau -1 kalau belum dibuka. */
	public static int correctIndex() { return info.correctPlus1() - 1; }
	/** Rebutan: pemain yang sedang menjawab (QUESTION) atau pemenang (JUDGING); NONE kalau tidak ada. */
	public static UUID focus() { return info.focus(); }
	public static boolean hasFocus() { return !QuizSession.NONE.equals(info.focus()); }
	public static boolean isLockedOut(UUID id) { return id != null && info.lockedOut().contains(id); }
	public static List<UUID> lockedOut() { return info.lockedOut(); }

	public static String kindLabel() {
		return switch (kind()) {
			case NORMAL -> "Biasa";
			case CHOICE -> "Pilihan Ganda";
			case BUZZER -> "Rebutan";
		};
	}

	public static List<PlayerEntry> participantEntries() {
		return players.stream().filter(PlayerEntry::participant).toList();
	}

	/** Peserta diurutkan dari skor tertinggi; skor sama diurutkan menurut nama. */
	public static List<PlayerEntry> ranking() {
		java.util.ArrayList<PlayerEntry> list = new java.util.ArrayList<>(participantEntries());
		list.sort((a, b) -> a.score() != b.score()
				? Integer.compare(b.score(), a.score())
				: a.name().compareToIgnoreCase(b.name()));
		return list;
	}

	public static int scoreOf(UUID id) {
		for (PlayerEntry e : players) if (e.id().equals(id)) return e.score();
		return 0;
	}

	public static String nameOf(UUID id) {
		for (PlayerEntry e : players) if (e.id().equals(id)) return e.name();
		return "?";
	}

	public static AnswerEntry answerOf(UUID id) {
		for (AnswerEntry a : answers) if (a.player().equals(id)) return a;
		return null;
	}

	public static long remainingMillis() {
		return phase == Phase.QUESTION ? Math.max(0L, endMillis - System.currentTimeMillis()) : 0L;
	}

	public static String phaseLabel() {
		return switch (phase) {
			case IDLE -> "Belum ada host";
			case LOBBY -> "Persiapan";
			case QUESTION -> "Pertanyaan berjalan";
			case JUDGING -> "Penilaian";
			case FINISHED -> "Kuis selesai";
		};
	}
}
