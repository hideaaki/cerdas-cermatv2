package com.example.cerdascermat.block;

import static com.example.cerdascermat.CerdasCermatMod.LOGGER;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Mengatur pemain yang duduk di Kursi. Tempat duduknya berupa armor stand marker tak terlihat
 * (dibuat lewat perintah vanilla) yang "ditunggangi" pemain; dibersihkan saat pemain berdiri,
 * keluar, atau kursinya hilang.
 */
public final class SeatManager {
	private SeatManager() {}

	/** Tinggi duduk dari dasar blok. Kalau badan pemain terlihat tenggelam / melayang di kursi, ubah angka ini. */
	private static final double SEAT_Y = 0.05;
	private static final String TAG_ALL = "cc_seat";

	private record Seat(BlockPos pos, String tag) {}

	private static final Map<UUID, Seat> SEATS = new HashMap<>();

	private static String tag(UUID id) {
		return "cc_seat_" + id.toString().replace("-", "");
	}

	private static void run(MinecraftServer server, String command) {
		try {
			CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput();
			server.getCommands().performPrefixedCommand(source, command);
		} catch (RuntimeException e) {
			LOGGER.warn("Perintah kursi gagal: {}", command, e);
		}
	}

	public static void sit(ServerPlayer player, BlockPos pos, Direction facing) {
		MinecraftServer server = player.getServer();
		if (server == null) return;
		UUID id = player.getUUID();

		if (player.getVehicle() != null) return; // sudah menunggangi sesuatu
		for (Map.Entry<UUID, Seat> e : SEATS.entrySet()) {
			if (e.getValue().pos().equals(pos) && !e.getKey().equals(id)) {
				player.displayClientMessage(Component.literal("Kursi ini sudah ditempati."), true);
				return;
			}
		}
		if (SEATS.containsKey(id)) release(server, id);

		String tag = tag(id);
		double x = pos.getX() + 0.5;
		double y = pos.getY() + SEAT_Y;
		double z = pos.getZ() + 0.5;
		String nbt = String.format(Locale.ROOT,
				"{Marker:1b,Invisible:1b,NoGravity:1b,Silent:1b,Invulnerable:1b,Rotation:[%.1ff,0.0f],Tags:[\"%s\",\"%s\"]}",
				facing.toYRot(), TAG_ALL, tag);
		run(server, String.format(Locale.ROOT,
				"execute as %s at @s positioned %.3f %.3f %.3f run summon minecraft:armor_stand ~ ~ ~ %s", id, x, y, z, nbt));
		run(server, "ride " + id + " mount @e[tag=" + tag + ",limit=1]");
		SEATS.put(id, new Seat(pos.immutable(), tag));
	}

	/** Hapus tempat duduk seorang pemain. */
	public static void release(MinecraftServer server, UUID id) {
		Seat seat = SEATS.remove(id);
		String tag = seat != null ? seat.tag() : tag(id);
		run(server, "kill @e[type=minecraft:armor_stand,tag=" + tag + "]");
	}

	/** Dipanggil berkala: bersihkan tempat duduk yang pemainnya sudah berdiri / keluar / kursinya hilang. */
	public static void tick(MinecraftServer server) {
		if (SEATS.isEmpty()) return;
		for (UUID id : java.util.List.copyOf(SEATS.keySet())) {
			Seat seat = SEATS.get(id);
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null || player.getVehicle() == null) {
				release(server, id);
				continue;
			}
			if (!(player.level().getBlockState(seat.pos()).getBlock() instanceof ChairBlock)) {
				run(server, "ride " + id + " dismount");
				release(server, id);
			}
		}
	}

	/** Hapus semua tempat duduk sisa (saat server mulai / berhenti). */
	public static void clearAll(MinecraftServer server) {
		SEATS.clear();
		run(server, "kill @e[type=minecraft:armor_stand,tag=" + TAG_ALL + "]");
	}
}
