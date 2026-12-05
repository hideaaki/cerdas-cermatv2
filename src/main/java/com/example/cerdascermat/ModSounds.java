package com.example.cerdascermat;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Suara kustom mod. File audionya ada di assets/cerdascermat/sounds dan didaftarkan di sounds.json. */
public final class ModSounds {
	private ModSounds() {}

	public static final SoundEvent TICK = register("tick");
	public static final SoundEvent TICK_FINAL = register("tick_final");
	public static final SoundEvent TIME_UP = register("time_up");
	public static final SoundEvent CORRECT = register("correct");
	public static final SoundEvent WRONG = register("wrong");
	public static final SoundEvent SPLAT = register("splat");
	public static final SoundEvent THROW = register("throw");
	public static final SoundEvent BUZZ = register("buzz");

	private static SoundEvent register(String name) {
		Identifier id = CerdasCermatMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Memaksa kelas ini dimuat (dan semua suara terdaftar) saat mod diinisialisasi. */
	public static void init() {}
}
