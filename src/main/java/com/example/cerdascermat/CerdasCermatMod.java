package com.example.cerdascermat;

import com.example.cerdascermat.block.ModBlocks;
import com.example.cerdascermat.block.SeatManager;
import com.example.cerdascermat.net.ModNetworking;
import com.example.cerdascermat.quiz.QuizSession;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CerdasCermatMod implements ModInitializer {
	public static final String MOD_ID = "cerdascermat";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Satu sesi kuis per server. Hanya diakses dari server thread. */
	public static final QuizSession SESSION = new QuizSession();

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModSounds.init();
		ModBlocks.init();
		ModNetworking.init();

		// Integrated server (singleplayer/LAN) dipakai ulang antar dunia, jadi reset tiap server start.
		ServerLifecycleEvents.SERVER_STARTING.register(server -> SESSION.reset());

		// Tempat duduk kursi: bersihkan sisa saat server mulai / berhenti, dan periksa tiap setengah detik.
		ServerLifecycleEvents.SERVER_STARTED.register(SeatManager::clearAll);
		ServerLifecycleEvents.SERVER_STOPPING.register(SeatManager::clearAll);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 == 0) SeatManager.tick(server);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				SeatManager.release(server, handler.getPlayer().getUUID()));

		LOGGER.info("Cerdas Cermat dimuat");
	}
}
