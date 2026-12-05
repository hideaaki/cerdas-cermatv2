package com.example.cerdascermat.net;

import com.example.cerdascermat.CerdasCermatMod;
import com.example.cerdascermat.quiz.QuizSession;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Semua paket mod. C2S = client ke server, S2C = server ke client. */
public final class QuizPayloads {
	private QuizPayloads() {}

	// ---------- data bersama ----------

	/** Satu baris pemain online beserta peran dan skornya. */
	public record PlayerEntry(UUID id, String name, int score, boolean participant) {
		public static final StreamCodec<ByteBuf, PlayerEntry> CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, PlayerEntry::id,
				ByteBufCodecs.stringUtf8(64), PlayerEntry::name,
				ByteBufCodecs.VAR_INT, PlayerEntry::score,
				ByteBufCodecs.BOOL, PlayerEntry::participant,
				PlayerEntry::new);
	}

	/** Jawaban satu peserta (hanya dikirim ke host). Kosong = belum menjawab. */
	public record AnswerEntry(UUID player, String answer, boolean judged) {
		public static final StreamCodec<ByteBuf, AnswerEntry> CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, AnswerEntry::player,
				ByteBufCodecs.stringUtf8(QuizSession.MAX_ANSWER_LEN), AnswerEntry::answer,
				ByteBufCodecs.BOOL, AnswerEntry::judged,
				AnswerEntry::new);
	}

	// ---------- client -> server ----------

	public record SyncRequestC2S() implements CustomPacketPayload {
		public static final Type<SyncRequestC2S> TYPE = new Type<>(CerdasCermatMod.id("sync_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncRequestC2S> CODEC =
				StreamCodec.unit(new SyncRequestC2S());

		@Override
		public Type<SyncRequestC2S> type() { return TYPE; }
	}

	public record SetHostC2S(UUID target) implements CustomPacketPayload {
		public static final Type<SetHostC2S> TYPE = new Type<>(CerdasCermatMod.id("set_host"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SetHostC2S> CODEC =
				StreamCodec.composite(UUIDUtil.STREAM_CODEC, SetHostC2S::target, SetHostC2S::new);

		@Override
		public Type<SetHostC2S> type() { return TYPE; }
	}

	public record ToggleParticipantC2S(UUID target) implements CustomPacketPayload {
		public static final Type<ToggleParticipantC2S> TYPE = new Type<>(CerdasCermatMod.id("toggle_participant"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ToggleParticipantC2S> CODEC =
				StreamCodec.composite(UUIDUtil.STREAM_CODEC, ToggleParticipantC2S::target, ToggleParticipantC2S::new);

		@Override
		public Type<ToggleParticipantC2S> type() { return TYPE; }
	}

	/**
	 * Host memulai pertanyaan baru dengan batas waktu (detik).
	 * kind = urutan QuizSession.Kind (0 biasa, 1 pilihan ganda, 2 rebutan);
	 * options dan correct hanya dipakai untuk pilihan ganda.
	 */
	public record StartQuestionC2S(String question, int seconds, int kind, List<String> options, int correct)
			implements CustomPacketPayload {
		public static final Type<StartQuestionC2S> TYPE = new Type<>(CerdasCermatMod.id("start_question"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StartQuestionC2S> CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(QuizSession.MAX_QUESTION_LEN), StartQuestionC2S::question,
				ByteBufCodecs.VAR_INT, StartQuestionC2S::seconds,
				ByteBufCodecs.VAR_INT, StartQuestionC2S::kind,
				ByteBufCodecs.stringUtf8(QuizSession.MAX_OPTION_LEN).apply(ByteBufCodecs.list()), StartQuestionC2S::options,
				ByteBufCodecs.VAR_INT, StartQuestionC2S::correct,
				StartQuestionC2S::new);

		@Override
		public Type<StartQuestionC2S> type() { return TYPE; }
	}

	public record SubmitAnswerC2S(String answer) implements CustomPacketPayload {
		public static final Type<SubmitAnswerC2S> TYPE = new Type<>(CerdasCermatMod.id("submit_answer"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SubmitAnswerC2S> CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(QuizSession.MAX_ANSWER_LEN), SubmitAnswerC2S::answer,
				SubmitAnswerC2S::new);

		@Override
		public Type<SubmitAnswerC2S> type() { return TYPE; }
	}

	public record EndQuestionC2S() implements CustomPacketPayload {
		public static final Type<EndQuestionC2S> TYPE = new Type<>(CerdasCermatMod.id("end_question"));
		public static final StreamCodec<RegistryFriendlyByteBuf, EndQuestionC2S> CODEC =
				StreamCodec.unit(new EndQuestionC2S());

		@Override
		public Type<EndQuestionC2S> type() { return TYPE; }
	}

	public record JudgeC2S(UUID target, boolean correct) implements CustomPacketPayload {
		public static final Type<JudgeC2S> TYPE = new Type<>(CerdasCermatMod.id("judge"));
		public static final StreamCodec<RegistryFriendlyByteBuf, JudgeC2S> CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, JudgeC2S::target,
				ByteBufCodecs.BOOL, JudgeC2S::correct,
				JudgeC2S::new);

		@Override
		public Type<JudgeC2S> type() { return TYPE; }
	}

	public record NextRoundC2S() implements CustomPacketPayload {
		public static final Type<NextRoundC2S> TYPE = new Type<>(CerdasCermatMod.id("next_round"));
		public static final StreamCodec<RegistryFriendlyByteBuf, NextRoundC2S> CODEC =
				StreamCodec.unit(new NextRoundC2S());

		@Override
		public Type<NextRoundC2S> type() { return TYPE; }
	}

	/** Host / OP mengakhiri seluruh kuis dan menampilkan papan skor. */
	public record EndQuizC2S() implements CustomPacketPayload {
		public static final Type<EndQuizC2S> TYPE = new Type<>(CerdasCermatMod.id("end_quiz"));
		public static final StreamCodec<RegistryFriendlyByteBuf, EndQuizC2S> CODEC =
				StreamCodec.unit(new EndQuizC2S());

		@Override
		public Type<EndQuizC2S> type() { return TYPE; }
	}

	/** Mulai kuis baru (skor direset) setelah papan skor. */
	public record NewQuizC2S() implements CustomPacketPayload {
		public static final Type<NewQuizC2S> TYPE = new Type<>(CerdasCermatMod.id("new_quiz"));
		public static final StreamCodec<RegistryFriendlyByteBuf, NewQuizC2S> CODEC =
				StreamCodec.unit(new NewQuizC2S());

		@Override
		public Type<NewQuizC2S> type() { return TYPE; }
	}

	/** Peserta memilih jawaban pilihan ganda (0 = A, 1 = B, ...). */
	public record SubmitChoiceC2S(int index) implements CustomPacketPayload {
		public static final Type<SubmitChoiceC2S> TYPE = new Type<>(CerdasCermatMod.id("submit_choice"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SubmitChoiceC2S> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, SubmitChoiceC2S::index,
				SubmitChoiceC2S::new);

		@Override
		public Type<SubmitChoiceC2S> type() { return TYPE; }
	}

	/** Tombol rebutan di layar (cadangan untuk tombol di Meja Rebutan). */
	public record BuzzC2S() implements CustomPacketPayload {
		public static final Type<BuzzC2S> TYPE = new Type<>(CerdasCermatMod.id("buzz"));
		public static final StreamCodec<RegistryFriendlyByteBuf, BuzzC2S> CODEC = StreamCodec.unit(new BuzzC2S());

		@Override
		public Type<BuzzC2S> type() { return TYPE; }
	}

	/** Host menilai jawaban pemain yang menekan tombol rebutan. */
	public record JudgeBuzzC2S(boolean correct) implements CustomPacketPayload {
		public static final Type<JudgeBuzzC2S> TYPE = new Type<>(CerdasCermatMod.id("judge_buzz"));
		public static final StreamCodec<RegistryFriendlyByteBuf, JudgeBuzzC2S> CODEC = StreamCodec.composite(
				ByteBufCodecs.BOOL, JudgeBuzzC2S::correct,
				JudgeBuzzC2S::new);

		@Override
		public Type<JudgeBuzzC2S> type() { return TYPE; }
	}

	// ---------- server -> client ----------

	/** Sisa waktu pertanyaan dan total waktunya, dalam tick server. */
	public record Timing(int remainingTicks, int totalTicks) {
		public static final StreamCodec<ByteBuf, Timing> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Timing::remainingTicks,
				ByteBufCodecs.VAR_INT, Timing::totalTicks,
				Timing::new);
	}

	/**
	 * Isi pertanyaan yang sedang berjalan.
	 * @param kind          urutan QuizSession.Kind
	 * @param correctPlus1  kunci pilihan ganda + 1, hanya terisi saat penilaian (0 = disembunyikan)
	 * @param focus         QUESTION: pemain yang sedang menjawab rebutan; JUDGING: pemenang rebutan; selain itu NONE
	 * @param lockedOut     pemain yang terkunci di soal rebutan ini
	 */
	public record QuestionInfo(String text, int kind, List<String> options, int correctPlus1, UUID focus,
			List<UUID> lockedOut) {
		public static final QuestionInfo EMPTY = new QuestionInfo("", 0, List.of(), 0, QuizSession.NONE, List.of());
		public static final StreamCodec<ByteBuf, QuestionInfo> CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(QuizSession.MAX_QUESTION_LEN), QuestionInfo::text,
				ByteBufCodecs.VAR_INT, QuestionInfo::kind,
				ByteBufCodecs.stringUtf8(QuizSession.MAX_OPTION_LEN).apply(ByteBufCodecs.list()), QuestionInfo::options,
				ByteBufCodecs.VAR_INT, QuestionInfo::correctPlus1,
				UUIDUtil.STREAM_CODEC, QuestionInfo::focus,
				UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), QuestionInfo::lockedOut,
				QuestionInfo::new);
	}

	/**
	 * Salinan status sesi untuk semua client. host == QuizSession.NONE artinya belum ada host.
	 * round = jumlah pertanyaan yang sudah dimulai (0 = kuis belum dimulai).
	 */
	public record SessionSyncS2C(UUID host, int phase, int round, QuestionInfo info, Timing timing,
			List<PlayerEntry> players) implements CustomPacketPayload {
		public static final Type<SessionSyncS2C> TYPE = new Type<>(CerdasCermatMod.id("session_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SessionSyncS2C> CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, SessionSyncS2C::host,
				ByteBufCodecs.VAR_INT, SessionSyncS2C::phase,
				ByteBufCodecs.VAR_INT, SessionSyncS2C::round,
				QuestionInfo.CODEC, SessionSyncS2C::info,
				Timing.CODEC, SessionSyncS2C::timing,
				PlayerEntry.CODEC.apply(ByteBufCodecs.list()), SessionSyncS2C::players,
				SessionSyncS2C::new);

		public int remainingTicks() { return timing.remainingTicks(); }
		public int totalTicks() { return timing.totalTicks(); }

		@Override
		public Type<SessionSyncS2C> type() { return TYPE; }
	}

	/** Daftar jawaban semua peserta, hanya untuk host. */
	public record HostAnswersS2C(List<AnswerEntry> answers) implements CustomPacketPayload {
		public static final Type<HostAnswersS2C> TYPE = new Type<>(CerdasCermatMod.id("host_answers"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HostAnswersS2C> CODEC = StreamCodec.composite(
				AnswerEntry.CODEC.apply(ByteBufCodecs.list()), HostAnswersS2C::answers,
				HostAnswersS2C::new);

		@Override
		public Type<HostAnswersS2C> type() { return TYPE; }
	}

	/**
	 * Hasil penilaian untuk satu peserta; memicu efek konfeti / tomat di client.
	 * group = true kalau banyak verdict keluar sekaligus (pilihan ganda): efek penuh hanya untuk pemain itu sendiri.
	 */
	public record VerdictS2C(UUID player, boolean correct, boolean group) implements CustomPacketPayload {
		public static final Type<VerdictS2C> TYPE = new Type<>(CerdasCermatMod.id("verdict"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VerdictS2C> CODEC = StreamCodec.composite(
				UUIDUtil.STREAM_CODEC, VerdictS2C::player,
				ByteBufCodecs.BOOL, VerdictS2C::correct,
				ByteBufCodecs.BOOL, VerdictS2C::group,
				VerdictS2C::new);

		@Override
		public Type<VerdictS2C> type() { return TYPE; }
	}
}
