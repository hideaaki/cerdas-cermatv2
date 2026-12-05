package com.example.cerdascermat.net;

import static com.example.cerdascermat.CerdasCermatMod.SESSION;

import com.example.cerdascermat.net.QuizPayloads.AnswerEntry;
import com.example.cerdascermat.net.QuizPayloads.BuzzC2S;
import com.example.cerdascermat.net.QuizPayloads.EndQuestionC2S;
import com.example.cerdascermat.net.QuizPayloads.EndQuizC2S;
import com.example.cerdascermat.net.QuizPayloads.HostAnswersS2C;
import com.example.cerdascermat.net.QuizPayloads.JudgeBuzzC2S;
import com.example.cerdascermat.net.QuizPayloads.JudgeC2S;
import com.example.cerdascermat.net.QuizPayloads.NewQuizC2S;
import com.example.cerdascermat.net.QuizPayloads.NextRoundC2S;
import com.example.cerdascermat.net.QuizPayloads.PlayerEntry;
import com.example.cerdascermat.net.QuizPayloads.QuestionInfo;
import com.example.cerdascermat.net.QuizPayloads.SessionSyncS2C;
import com.example.cerdascermat.net.QuizPayloads.SetHostC2S;
import com.example.cerdascermat.net.QuizPayloads.StartQuestionC2S;
import com.example.cerdascermat.net.QuizPayloads.SubmitAnswerC2S;
import com.example.cerdascermat.net.QuizPayloads.SubmitChoiceC2S;
import com.example.cerdascermat.net.QuizPayloads.SyncRequestC2S;
import com.example.cerdascermat.net.QuizPayloads.Timing;
import com.example.cerdascermat.net.QuizPayloads.ToggleParticipantC2S;
import com.example.cerdascermat.net.QuizPayloads.VerdictS2C;
import com.example.cerdascermat.quiz.QuizSession.Caller;
import com.example.cerdascermat.quiz.QuizSession.Kind;
import com.example.cerdascermat.quiz.QuizSession.Phase;
import com.example.cerdascermat.quiz.QuizSession.Verdict;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

public final class ModNetworking {
	private ModNetworking() {}

	public static void init() {
		// Tipe paket (harus didaftarkan di sisi common supaya client & server sama-sama tahu)
		PayloadTypeRegistry.playC2S().register(SyncRequestC2S.TYPE, SyncRequestC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(SetHostC2S.TYPE, SetHostC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(ToggleParticipantC2S.TYPE, ToggleParticipantC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(StartQuestionC2S.TYPE, StartQuestionC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(SubmitAnswerC2S.TYPE, SubmitAnswerC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(SubmitChoiceC2S.TYPE, SubmitChoiceC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(BuzzC2S.TYPE, BuzzC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(JudgeBuzzC2S.TYPE, JudgeBuzzC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(EndQuestionC2S.TYPE, EndQuestionC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(JudgeC2S.TYPE, JudgeC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(NextRoundC2S.TYPE, NextRoundC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(EndQuizC2S.TYPE, EndQuizC2S.CODEC);
		PayloadTypeRegistry.playC2S().register(NewQuizC2S.TYPE, NewQuizC2S.CODEC);
		PayloadTypeRegistry.playS2C().register(SessionSyncS2C.TYPE, SessionSyncS2C.CODEC);
		PayloadTypeRegistry.playS2C().register(HostAnswersS2C.TYPE, HostAnswersS2C.CODEC);
		PayloadTypeRegistry.playS2C().register(VerdictS2C.TYPE, VerdictS2C.CODEC);

		// Handler server. Semua input client dianggap tidak dipercaya: selalu divalidasi di QuizSession.
		ServerPlayNetworking.registerGlobalReceiver(SyncRequestC2S.TYPE,
				(payload, ctx) -> sendTo(ctx.server(), ctx.player()));

		ServerPlayNetworking.registerGlobalReceiver(SetHostC2S.TYPE, (payload, ctx) -> {
			if (!isOnline(ctx.server(), payload.target())) return;
			Caller caller = caller(ctx.server(), ctx.player());
			if (SESSION.setHost(caller, payload.target())) {
				afterChange(ctx.server());
			} else if (!SESSION.canManageRoles(caller)) {
				ctx.player().sendSystemMessage(
						Component.literal("[Cerdas Cermat] Hanya OP server atau host yang boleh mengatur host."));
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(ToggleParticipantC2S.TYPE, (payload, ctx) -> {
			if (!isOnline(ctx.server(), payload.target())) return;
			if (SESSION.toggleParticipant(caller(ctx.server(), ctx.player()), payload.target())) {
				afterChange(ctx.server());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(StartQuestionC2S.TYPE, (payload, ctx) -> {
			Kind[] kinds = Kind.values();
			if (payload.kind() < 0 || payload.kind() >= kinds.length) return;
			int now = ctx.server().getTickCount();
			if (SESSION.startQuestion(ctx.player().getUUID(), payload.question(), payload.seconds(), now,
					kinds[payload.kind()], payload.options(), payload.correct())) {
				afterChange(ctx.server());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(SubmitAnswerC2S.TYPE, (payload, ctx) -> {
			Phase before = SESSION.phase();
			if (SESSION.submitAnswer(ctx.player().getUUID(), payload.answer())) afterSubmit(ctx.server(), before);
		});

		ServerPlayNetworking.registerGlobalReceiver(SubmitChoiceC2S.TYPE, (payload, ctx) -> {
			Phase before = SESSION.phase();
			if (SESSION.submitChoice(ctx.player().getUUID(), payload.index())) afterSubmit(ctx.server(), before);
		});

		ServerPlayNetworking.registerGlobalReceiver(BuzzC2S.TYPE,
				(payload, ctx) -> buzz(ctx.server(), ctx.player()));

		ServerPlayNetworking.registerGlobalReceiver(JudgeBuzzC2S.TYPE, (payload, ctx) -> {
			if (SESSION.judgeBuzz(ctx.player().getUUID(), payload.correct(), ctx.server().getTickCount())) {
				afterChange(ctx.server());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(EndQuestionC2S.TYPE, (payload, ctx) -> {
			if (SESSION.endQuestionNow(ctx.player().getUUID())) afterChange(ctx.server());
		});

		ServerPlayNetworking.registerGlobalReceiver(JudgeC2S.TYPE, (payload, ctx) -> {
			if (SESSION.judge(ctx.player().getUUID(), payload.target(), payload.correct())) afterChange(ctx.server());
		});

		ServerPlayNetworking.registerGlobalReceiver(NextRoundC2S.TYPE, (payload, ctx) -> {
			if (SESSION.nextRound(ctx.player().getUUID())) afterChange(ctx.server());
		});

		ServerPlayNetworking.registerGlobalReceiver(EndQuizC2S.TYPE, (payload, ctx) -> {
			if (SESSION.endQuiz(caller(ctx.server(), ctx.player()))) afterChange(ctx.server());
		});

		ServerPlayNetworking.registerGlobalReceiver(NewQuizC2S.TYPE, (payload, ctx) -> {
			if (SESSION.newQuiz(caller(ctx.server(), ctx.player()))) afterChange(ctx.server());
		});

		// Waktu habis ditentukan server, bukan client.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (SESSION.tick(server.getTickCount())) afterChange(server);
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> broadcast(server, null));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			SESSION.playerLeft(id, server.getTickCount());
			broadcast(server, id); // daftar pemain berubah, jadi selalu broadcast
			flushVerdicts(server);
		});
	}

	// ---------- tombol rebutan (dipakai juga oleh blok Meja Rebutan) ----------

	/**
	 * Pemain menekan tombol rebutan, dari layar atau dari blok Meja Rebutan.
	 * @return true kalau tekanan diterima (pemain itu yang berhak menjawab)
	 */
	public static boolean buzz(MinecraftServer server, ServerPlayer player) {
		if (SESSION.buzz(player.getUUID(), server.getTickCount())) {
			afterChange(server);
			return true;
		}
		String why = SESSION.buzzRejectReason(player.getUUID());
		if (!why.isEmpty()) player.displayClientMessage(Component.literal(why), true);
		return false;
	}

	// ---------- hak akses ----------

	/** OP server (izin gamemaster ke atas). API izin berubah di 1.21.11. */
	private static boolean isAdmin(ServerPlayer player) {
		return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	private static boolean noAdminOnline(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (isAdmin(p)) return false;
		}
		return true;
	}

	private static Caller caller(MinecraftServer server, ServerPlayer player) {
		return new Caller(player.getUUID(), isAdmin(player), noAdminOnline(server));
	}

	// ---------- pengiriman status ----------

	private static boolean isOnline(MinecraftServer server, UUID id) {
		return server.getPlayerList().getPlayer(id) != null;
	}

	private static List<PlayerEntry> roster(MinecraftServer server, UUID exclude) {
		Set<UUID> parts = new HashSet<>(SESSION.participants());
		List<PlayerEntry> list = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			UUID id = p.getUUID();
			if (id.equals(exclude)) continue;
			list.add(new PlayerEntry(id, p.getName().getString(), SESSION.score(id), parts.contains(id)));
		}
		return list;
	}

	private static QuestionInfo questionInfo() {
		boolean active = SESSION.phase() == Phase.QUESTION || SESSION.phase() == Phase.JUDGING;
		return new QuestionInfo(
				SESSION.question(),
				SESSION.kind().ordinal(),
				active ? SESSION.options() : List.of(),
				SESSION.correctPlus1(),
				SESSION.focus(),
				active ? SESSION.lockedOut() : List.of());
	}

	private static SessionSyncS2C snapshot(MinecraftServer server, UUID exclude) {
		return new SessionSyncS2C(
				SESSION.host(),
				SESSION.phase().ordinal(),
				SESSION.round(),
				questionInfo(),
				new Timing(SESSION.remainingTicks(server.getTickCount()), SESSION.totalTicks()),
				roster(server, exclude));
	}

	private static HostAnswersS2C hostAnswers() {
		List<AnswerEntry> list = new ArrayList<>();
		for (UUID id : SESSION.participants()) {
			list.add(new AnswerEntry(id, SESSION.answerOf(id), SESSION.isJudged(id)));
		}
		return new HostAnswersS2C(list);
	}

	/** Kirim status ke satu pemain (plus daftar jawaban kalau dia host). */
	private static void sendTo(MinecraftServer server, ServerPlayer player) {
		ServerPlayNetworking.send(player, snapshot(server, null));
		if (SESSION.isHost(player.getUUID())) ServerPlayNetworking.send(player, hostAnswers());
	}

	public static void broadcast(MinecraftServer server, UUID exclude) {
		SessionSyncS2C packet = snapshot(server, exclude);
		HostAnswersS2C answers = hostAnswers();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.getUUID().equals(exclude)) continue;
			ServerPlayNetworking.send(p, packet);
			if (SESSION.isHost(p.getUUID())) ServerPlayNetworking.send(p, answers);
		}
	}

	/** Setelah status berubah: kirim status terbaru ke semua, lalu efek penilaian yang menunggu. */
	private static void afterChange(MinecraftServer server) {
		broadcast(server, null);
		flushVerdicts(server);
	}

	/** Setelah peserta mengirim jawaban: kalau fase tidak berubah cukup host yang perlu tahu. */
	private static void afterSubmit(MinecraftServer server, Phase before) {
		if (SESSION.phase() != before) {
			afterChange(server);
		} else {
			ServerPlayer host = server.getPlayerList().getPlayer(SESSION.host());
			if (host != null) ServerPlayNetworking.send(host, hostAnswers());
		}
	}

	/** Verdict hanya untuk yang ikut kuis (host + peserta). */
	private static void flushVerdicts(MinecraftServer server) {
		List<Verdict> verdicts = SESSION.drainVerdicts();
		if (verdicts.isEmpty()) return;
		Set<UUID> audience = new HashSet<>(SESSION.participants());
		audience.add(SESSION.host());
		for (Verdict v : verdicts) {
			VerdictS2C packet = new VerdictS2C(v.player(), v.correct(), v.group());
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (audience.contains(p.getUUID())) ServerPlayNetworking.send(p, packet);
			}
		}
	}
}
