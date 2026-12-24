package gibsandgunpowder.registry;

import gibsandgunpowder.GibsAndGunpowder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	public static final SoundEvent PISTOL_FIRE = register("pistol_fire");
	public static final SoundEvent REVOLVER_FIRE = register("revolver_fire");
	public static final SoundEvent PUMP_SHOTGUN_FIRE = register("pump_shotgun_fire");
	public static final SoundEvent SMG_FIRE = register("smg_fire");
	public static final SoundEvent ASSAULT_RIFLE_FIRE = register("assault_rifle_fire");
	public static final SoundEvent SNIPER_RIFLE_FIRE = register("sniper_rifle_fire");
	public static final SoundEvent GATLING_GUN_FIRE = register("gatling_gun_fire");
	public static final SoundEvent GATLING_SPIN = register("gatling_spin");
	public static final SoundEvent ROCKET_LAUNCH = register("rocket_launch");
	public static final SoundEvent CLUCK_CANNON_FIRE = register("cluck_cannon_fire");
	public static final SoundEvent CHICKEN_BOMB_CLUCK = register("chicken_bomb_cluck");
	public static final SoundEvent GRENADE_THROW = register("grenade_throw");
	public static final SoundEvent DRY_FIRE = register("dry_fire");
	public static final SoundEvent MAGAZINE_OUT = register("magazine_out");
	public static final SoundEvent MAGAZINE_IN = register("magazine_in");
	public static final SoundEvent SHELL_IN = register("shell_in");
	public static final SoundEvent MOB_AIM = register("mob_aim");
	public static final SoundEvent GOGGLES_ON = register("goggles_on");
	public static final SoundEvent GOGGLES_OFF = register("goggles_off");
	public static final SoundEvent SPLAT = register("splat");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = GibsAndGunpowder.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void initialize() {
	}
}
