package com.example.cerdascermat.quiz;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Status kuis di server. Sengaja TIDAK meng-import kelas Minecraft supaya mudah dites.
 * Server adalah satu-satunya sumber kebenaran; client hanya menerima salinan.
 *
 * Alur fase: IDLE -> LOBBY -> QUESTION -> JUDGING -> LOBBY -> ... -> FINISHED -> (kuis baru) LOBBY
 *
 * Tiga jenis soal:
 * - NORMAL : peserta mengetik jawaban, host menilai Benar / Salah.
 * - CHOICE : pilihan ganda A-D, dinilai otomatis oleh server.
 * - BUZZER : rebutan. Siapa yang menekan tombol lebih dulu menjawab, host menilai. Salah = terkunci,
 *            tombol terbuka lagi untuk yang lain. Benar = dapat poin dan soal selesai.
 */
public final class QuizSession {
	public static final UUID NONE = new UUID(0L, 0L);
	public static final int MAX_QUESTION_LEN = 200;
	public static final int MAX_ANSWER_LEN = 100;
	public static final int MAX_OPTION_LEN = 60;
	public static final int MAX_OPTIONS = 4;
	public static final int MIN_SECONDS = 1;
	public static final int MAX_SECONDS = 600;
	/** Waktu menjawab setelah menekan tombol rebutan (15 detik). */
	public static final int BUZZ_ANSWER_TICKS = 300;

	public enum Phase { IDLE, LOBBY, QUESTION, JUDGING, FINISHED }

	public enum Kind { NORMAL, CHOICE, BUZZER }

	/**
	 * Siapa yang memanggil aksi.
	 * @param admin          OP server (izin gamemaster ke atas)
	 * @param noAdminOnline  tidak ada OP yang online, dipakai supaya LAN / server tanpa OP tetap bisa mulai
	 */
	public record Caller(UUID id, boolean admin, boolean noAdminOnline) {}

	/**
	 * Hasil penilaian yang perlu dikirim ke client sebagai efek konfeti / tomat.
	 * @param group true kalau banyak verdict keluar sekaligus (pilihan ganda); client hanya menampilkan
	 *              efek penuh untuk pemain yang bersangkutan.
	 */
	public record Verdict(UUID player, boolean correct, boolean group) {}

	private UUID host;
	private final Set<UUID> participants = new LinkedHashSet<>();
	private final Map<UUID, Integer> scores = new HashMap<>();
	private final Map<UUID, String> answers = new LinkedHashMap<>();
	private final Set<UUID> judged = new HashSet<>();
	private Phase phase = Phase.IDLE;
	private String question = "";
	private int totalTicks;
	private long endTick;
	/** Jumlah pertanyaan yang sudah dimulai di kuis ini; 0 = kuis belum dimulai. */
	private int round;

	// ----- khusus jenis soal -----
	private Kind kind = Kind.NORMAL;
	private final List<String> options = new ArrayList<>();
	private int correctIndex = -1;
	private final Map<UUID, Integer> choices = new HashMap<>();
	private UUID buzzedBy;
	private UUID winner;
	private final Set<UUID> lockedOut = new LinkedHashSet<>();
	private int baseTicks;
	private final List<Verdict> pending = new ArrayList<>();

	public void reset() {
		host = null;
		participants.clear();
		scores.clear();
		clearQuestion();
		phase = Phase.IDLE;
		totalTicks = 0;
		endTick = 0;
		round = 0;
	}

	private void clearQuestion() {
		question = "";
		answers.clear();
		judged.clear();
		kind = Kind.NORMAL;
		options.clear();
		correctIndex = -1;
		choices.clear();
		buzzedBy = null;
		winner = null;
		lockedOut.clear();
		pending.clear();
	}

	public boolean isHost(UUID actor) {
		return host != null && host.equals(actor);
	}

	/**
	 * Siapa yang boleh menunjuk host.
	 * - OP selalu boleh.
	 * - Host boleh menyerahkan perannya.
	 * - Kalau belum ada host dan tidak ada OP online, siapa saja boleh menunjuk host pertama.
	 */
	public boolean canManageRoles(Caller c) {
		return c.admin() || isHost(c.id()) || (host == null && c.noAdminOnline());
	}

	private boolean hostOrAdmin(Caller c) {
		return c.admin() || isHost(c.id());
	}

	private boolean lobbyLike() {
		return phase == Phase.IDLE || phase == Phase.LOBBY;
	}

	public boolean setHost(Caller c, UUID target) {
		if (!canManageRoles(c) || !lobbyLike()) return false;
		host = target;
		if (participants.remove(target)) scores.remove(target);
		phase = Phase.LOBBY;
		return true;
	}

	public boolean toggleParticipant(Caller c, UUID target) {
		if (!hostOrAdmin(c) || host == null || target.equals(host) || phase != Phase.LOBBY) return false;
		if (participants.remove(target)) {
			scores.remove(target);
		} else {
			participants.add(target);
			scores.putIfAbsent(target, 0);
		}
		return true;
	}

	/**
	 * Mulai pertanyaan baru.
	 * @param optionsIn  hanya untuk CHOICE: sampai 4 pilihan (yang kosong dibuang)
	 * @param correctIn  hanya untuk CHOICE: indeks (0-3) pilihan yang benar, menurut urutan optionsIn
	 */
	public boolean startQuestion(UUID actor, String text, int seconds, int nowTick,
			Kind newKind, List<String> optionsIn, int correctIn) {
		if (!isHost(actor) || phase != Phase.LOBBY || participants.isEmpty() || newKind == null) return false;
		String q = text == null ? "" : text.strip();
		if (q.isEmpty()) return false;
		if (q.length() > MAX_QUESTION_LEN) q = q.substring(0, MAX_QUESTION_LEN);

		List<String> opts = new ArrayList<>();
		int correct = -1;
		if (newKind == Kind.CHOICE) {
			if (optionsIn == null) return false;
			for (int i = 0; i < Math.min(MAX_OPTIONS, optionsIn.size()); i++) {
				String o = optionsIn.get(i) == null ? "" : optionsIn.get(i).strip();
				if (o.length() > MAX_OPTION_LEN) o = o.substring(0, MAX_OPTION_LEN);
				if (o.isEmpty()) {
					if (i == correctIn) return false; // kunci menunjuk pilihan kosong
					continue;
				}
				if (i == correctIn) correct = opts.size();
				opts.add(o);
			}
			if (opts.size() < 2 || correct < 0) return false;
		}

		int secs = Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, seconds));
		clearQuestion();
		question = q;
		kind = newKind;
		options.addAll(opts);
		correctIndex = correct;
		baseTicks = secs * 20;
		totalTicks = baseTicks;
		endTick = (long) nowTick + totalTicks;
		round++;
		phase = Phase.QUESTION;
		return true;
	}

	/** Jawaban ketikan: soal NORMAL (semua peserta) atau BUZZER (hanya yang sedang menjawab). */
	public boolean submitAnswer(UUID actor, String text) {
		if (phase != Phase.QUESTION || !participants.contains(actor)) return false;
		if (kind == Kind.CHOICE) return false;
		if (kind == Kind.BUZZER && !actor.equals(buzzedBy)) return false;
		String a = text == null ? "" : text.strip();
		if (a.isEmpty()) return false;
		if (a.length() > MAX_ANSWER_LEN) a = a.substring(0, MAX_ANSWER_LEN);
		answers.put(actor, a);
		return true;
	}

	/** Pilihan ganda. Boleh ganti pilihan selama waktu berjalan. Kalau semua sudah memilih, soal langsung selesai. */
	public boolean submitChoice(UUID actor, int index) {
		if (phase != Phase.QUESTION || kind != Kind.CHOICE || !participants.contains(actor)) return false;
		if (index < 0 || index >= options.size()) return false;
		choices.put(actor, index);
		answers.put(actor, String.valueOf((char) ('A' + index)));
		if (choices.keySet().containsAll(participants)) finishChoice();
		return true;
	}

	/** Alasan tombol rebutan ditolak (untuk pesan ke pemain); string kosong kalau boleh. */
	public String buzzRejectReason(UUID actor) {
		if (phase != Phase.QUESTION || kind != Kind.BUZZER) return "Tidak ada soal rebutan yang sedang berjalan.";
		if (!participants.contains(actor)) return "Kamu bukan peserta kuis.";
		if (lockedOut.contains(actor)) return "Kamu sudah terkunci di soal ini.";
		if (buzzedBy != null) return "Sudah ada yang menekan lebih dulu.";
		return "";
	}

	/** Tekan tombol rebutan. Yang pertama menekan mendapat kesempatan menjawab. */
	public boolean buzz(UUID actor, int nowTick) {
		if (!buzzRejectReason(actor).isEmpty()) return false;
		buzzedBy = actor;
		answers.clear();
		totalTicks = BUZZ_ANSWER_TICKS;
		endTick = (long) nowTick + BUZZ_ANSWER_TICKS;
		return true;
	}

	/** Host menilai jawaban pemain yang menekan tombol. */
	public boolean judgeBuzz(UUID actor, boolean correct, int nowTick) {
		if (!isHost(actor) || phase != Phase.QUESTION || kind != Kind.BUZZER || buzzedBy == null) return false;
		resolveBuzz(correct, nowTick);
		return true;
	}

	private void resolveBuzz(boolean correct, int nowTick) {
		UUID id = buzzedBy;
		pending.add(new Verdict(id, correct, false));
		buzzedBy = null;
		answers.remove(id);
		if (correct) {
			scores.merge(id, 1, Integer::sum);
			winner = id;
			phase = Phase.JUDGING;
			return;
		}
		lockedOut.add(id);
		if (lockedOut.containsAll(participants)) {
			phase = Phase.JUDGING;
			return;
		}
		totalTicks = baseTicks; // tombol dibuka lagi untuk peserta lain
		endTick = (long) nowTick + baseTicks;
	}

	private void finishChoice() {
		phase = Phase.JUDGING;
		for (UUID id : participants) {
			judged.add(id);
			Integer c = choices.get(id);
			if (c == null) continue; // tidak menjawab: tanpa poin dan tanpa efek
			boolean ok = c == correctIndex;
			if (ok) scores.merge(id, 1, Integer::sum);
			pending.add(new Verdict(id, ok, true));
		}
	}

	public boolean endQuestionNow(UUID actor) {
		if (!isHost(actor) || phase != Phase.QUESTION) return false;
		if (kind == Kind.CHOICE) {
			finishChoice();
		} else {
			buzzedBy = null;
			phase = Phase.JUDGING;
		}
		return true;
	}

	/** Dipanggil tiap server tick. @return true kalau status berubah. */
	public boolean tick(int nowTick) {
		if (phase != Phase.QUESTION || nowTick < endTick) return false;
		if (kind == Kind.BUZZER && buzzedBy != null) {
			resolveBuzz(false, nowTick); // waktu menjawab habis = salah
		} else if (kind == Kind.CHOICE) {
			finishChoice();
		} else {
			buzzedBy = null;
			phase = Phase.JUDGING;
		}
		return true;
	}

	/** Penilaian manual, hanya untuk soal NORMAL. */
	public boolean judge(UUID actor, UUID target, boolean correct) {
		if (!isHost(actor) || phase != Phase.JUDGING || kind != Kind.NORMAL) return false;
		if (!participants.contains(target) || judged.contains(target)) return false;
		judged.add(target);
		if (correct) scores.merge(target, 1, Integer::sum);
		pending.add(new Verdict(target, correct, false));
		return true;
	}

	public boolean nextRound(UUID actor) {
		if (!isHost(actor) || phase != Phase.JUDGING) return false;
		phase = Phase.LOBBY;
		clearQuestion();
		return true;
	}

	/** Akhiri seluruh kuis dan tampilkan papan skor. Host atau OP, dari fase mana pun yang aktif. */
	public boolean endQuiz(Caller c) {
		if (!hostOrAdmin(c) || phase == Phase.IDLE || phase == Phase.FINISHED) return false;
		phase = Phase.FINISHED;
		clearQuestion();
		return true;
	}

	/** Mulai kuis baru dengan peserta yang sama; semua skor kembali ke 0. */
	public boolean newQuiz(Caller c) {
		if (!hostOrAdmin(c) || phase != Phase.FINISHED) return false;
		for (UUID id : participants) scores.put(id, 0);
		round = 0;
		phase = Phase.LOBBY;
		return true;
	}

	/** @return true kalau status berubah dan perlu di-broadcast. */
	public boolean playerLeft(UUID id, int nowTick) {
		boolean changed = participants.remove(id);
		scores.remove(id);
		answers.remove(id);
		judged.remove(id);
		choices.remove(id);
		lockedOut.remove(id);
		if (id.equals(host)) {
			host = null;
			phase = Phase.IDLE;
			clearQuestion();
			round = 0;
			return true;
		}
		if (phase == Phase.QUESTION && changed) {
			if (id.equals(buzzedBy)) { // yang sedang menjawab keluar: buka tombol lagi
				buzzedBy = null;
				totalTicks = baseTicks;
				endTick = (long) nowTick + baseTicks;
			}
			if (kind == Kind.CHOICE && !participants.isEmpty() && choices.keySet().containsAll(participants)) {
				finishChoice();
			} else if (kind == Kind.BUZZER && buzzedBy == null
					&& (participants.isEmpty() || lockedOut.containsAll(participants))) {
				phase = Phase.JUDGING;
			}
		}
		return changed;
	}

	/** Ambil dan kosongkan antrean verdict yang harus dikirim sebagai efek. */
	public List<Verdict> drainVerdicts() {
		List<Verdict> out = new ArrayList<>(pending);
		pending.clear();
		return out;
	}

	public int remainingTicks(int nowTick) {
		return phase == Phase.QUESTION ? (int) Math.max(0L, endTick - nowTick) : 0;
	}

	/** Kunci jawaban pilihan ganda (+1), baru dibuka setelah waktu habis; 0 = disembunyikan. */
	public int correctPlus1() {
		return phase == Phase.JUDGING && kind == Kind.CHOICE ? correctIndex + 1 : 0;
	}

	/** QUESTION: yang sedang menjawab (rebutan). JUDGING: pemenang rebutan. Selain itu NONE. */
	public UUID focus() {
		if (phase == Phase.QUESTION && buzzedBy != null) return buzzedBy;
		if (phase == Phase.JUDGING && winner != null) return winner;
		return NONE;
	}

	public UUID host() { return host == null ? NONE : host; }
	public List<UUID> participants() { return new ArrayList<>(participants); }
	public Phase phase() { return phase; }
	public Kind kind() { return kind; }
	public String question() { return question; }
	public List<String> options() { return new ArrayList<>(options); }
	public List<UUID> lockedOut() { return new ArrayList<>(lockedOut); }
	public int totalTicks() { return totalTicks; }
	public int round() { return round; }
	public int score(UUID id) { return scores.getOrDefault(id, 0); }
	public String answerOf(UUID id) { return answers.getOrDefault(id, ""); }
	public boolean isJudged(UUID id) { return judged.contains(id); }
}
