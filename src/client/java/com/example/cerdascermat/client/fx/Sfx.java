package com.example.cerdascermat.client.fx;

import com.example.cerdascermat.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Suara kustom mod (ModSounds, file .ogg di assets/cerdascermat/sounds), ditambah beberapa suara
 * bawaan Minecraft untuk memeriahkan jawaban benar.
 */
public final class Sfx {
	private Sfx() {}

	// Dua overload supaya aman baik field SoundEvents bertipe SoundEvent maupun Holder<SoundEvent>.
	private static void play(SoundEvent e, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
	}

	private static void play(Holder<SoundEvent> e, float pitch, float volume) {
		play(e.value(), pitch, volume);
	}

	/** Detak tiap detik; makin cepat dan tinggi di 3 detik terakhir. */
	public static void tick(int secondsLeft) {
		if (secondsLeft > 3) {
			play(ModSounds.TICK, 1.0f, 0.8f);
		} else {
			float up = (3 - secondsLeft) * 0.2f;
			play(ModSounds.TICK_FINAL, 0.9f + up, 1.0f);
			play(ModSounds.TICK, 1.2f + up, 1.0f);
		}
	}

	public static void timeUp() {
		play(ModSounds.TIME_UP, 1.0f, 1.0f);
	}

	public static void correct() {
		play(ModSounds.CORRECT, 1.0f, 1.0f);
		play(SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 0.8f);
		play(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.1f, 0.8f);
	}

	public static void buzz() {
		play(ModSounds.BUZZ, 1.0f, 1.0f);
	}

	public static void wrong() {
		play(ModSounds.WRONG, 1.0f, 1.0f);
	}

	public static void throwTomato() {
		play(ModSounds.THROW, 1.0f, 0.8f);
	}

	public static void splat() {
		play(ModSounds.SPLAT, 1.0f, 1.0f);
	}
}
