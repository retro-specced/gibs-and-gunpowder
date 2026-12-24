package gibsandgunpowder.gun;

import java.util.function.Supplier;

import gibsandgunpowder.registry.ModItems;
import gibsandgunpowder.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Every balance number for every gun, in one place. Recoil is written relative to the pistol. */
public final class GunStats {
	/** Scales every gun's recoil together. Raised from 1 after playtesting asked for half as much again. */
	private static final float RECOIL_INTENSITY = 1.5F;

	/** What leaves the barrel. */
	public enum Shot {
		BULLET, ROCKET, CHICKEN
	}

	/**
	 * @param climb degrees each shot pushes the aim upwards
	 * @param sway  largest random sideways push, in degrees
	 * @param kick  how far the gun jumps back in the hand, where 1 is a pistol
	 */
	public record Recoil(float climb, float sway, float kick) {
	}

	/** Pistol damage is 5.5 rather than 5, because a zombie's natural armour would otherwise leave it alive on a sliver of health. */
	public static final GunStats PISTOL = new GunStats(() -> ModItems.LIGHT_ROUND, () -> ModSounds.PISTOL_FIRE)
			.damage(5.5F, 2.0F).clip(12, 25).timing(4, false).reach(64.0, 1.0F).recoil(5.0F, 1.2F, 1.0F).durability(400);
	public static final GunStats REVOLVER = new GunStats(() -> ModItems.HEAVY_ROUND, () -> ModSounds.REVOLVER_FIRE)
			.damage(11.0F, 2.5F).clip(6, 45).timing(10, false).reach(80.0, 0.6F).recoil(10.0F, 2.0F, 1.6F).durability(350);
	public static final GunStats PUMP_SHOTGUN = new GunStats(() -> ModItems.SHOTGUN_SHELL, () -> ModSounds.PUMP_SHOTGUN_FIRE)
			.damage(3.5F, 1.5F).pellets(8).clip(6, 11).loadsSingly().timing(17, false).reach(28.0, 6.0F).recoil(11.0F, 2.5F, 1.9F).durability(350);
	public static final GunStats SMG = new GunStats(() -> ModItems.LIGHT_ROUND, () -> ModSounds.SMG_FIRE)
			.damage(3.5F, 1.7F).clip(30, 35).timing(2, true).reach(48.0, 3.2F).recoil(1.5F, 1.0F, 0.55F).durability(1200);
	public static final GunStats ASSAULT_RIFLE = new GunStats(() -> ModItems.HEAVY_ROUND, () -> ModSounds.ASSAULT_RIFLE_FIRE)
			.damage(6.0F, 2.0F).clip(30, 40).timing(3, true).reach(80.0, 1.6F).recoil(2.4F, 0.9F, 0.75F).durability(1200);
	public static final GunStats SNIPER_RIFLE = new GunStats(() -> ModItems.HEAVY_ROUND, () -> ModSounds.SNIPER_RIFLE_FIRE)
			.damage(22.0F, 3.0F).clip(5, 55).timing(30, false).reach(192.0, 5.0F).scoped().recoil(12.0F, 1.5F, 1.8F).durability(300);
	public static final GunStats GATLING_GUN = new GunStats(() -> ModItems.LIGHT_ROUND, () -> ModSounds.GATLING_GUN_FIRE)
			.damage(4.0F, 1.5F).clip(200, 100).timing(1, true).spinUp(20).reach(64.0, 3.0F).noAiming().slows(0.4F).recoil(0.7F, 0.7F, 0.35F).durability(4000);
	public static final GunStats ROCKET_LAUNCHER = new GunStats(() -> ModItems.ROCKET, () -> ModSounds.ROCKET_LAUNCH)
			.fires(Shot.ROCKET).clip(1, 45).timing(10, false).reach(0.0, 0.5F).slows(0.15F).recoil(8.0F, 2.0F, 1.9F).durability(150);
	public static final GunStats CLUCK_CANNON = new GunStats(() -> Items.EGG, () -> ModSounds.CLUCK_CANNON_FIRE)
			.ammoTag(ItemTags.EGGS).fires(Shot.CHICKEN).clip(4, 40).timing(14, false).reach(0.0, 1.0F).noAiming().recoil(6.0F, 2.5F, 1.5F).durability(200);

	private final Supplier<Item> ammo;
	private final Supplier<SoundEvent> fireSound;
	private @Nullable TagKey<Item> ammoTag;
	private Shot shot = Shot.BULLET;
	private float damage;
	private float headshotMultiplier = 1.0F;
	private int pellets = 1;
	private int clip;
	private int reloadTicks;
	private boolean loadsSingly;
	private int fireInterval;
	private boolean automatic;
	private int spinUp;
	private double range;
	private float spread;
	private boolean aims = true;
	private boolean scoped;
	private float slowdown;
	private int durability;
	private Recoil recoil = new Recoil(0.0F, 0.0F, 0.0F);

	private GunStats(Supplier<Item> ammo, Supplier<SoundEvent> fireSound) {
		this.ammo = ammo;
		this.fireSound = fireSound;
	}

	/** Damage in half-hearts per bullet or pellet, and how much a hit to the head multiplies it. */
	private GunStats damage(float damage, float headshotMultiplier) {
		this.damage = damage;
		this.headshotMultiplier = headshotMultiplier;
		return this;
	}

	private GunStats pellets(int pellets) {
		this.pellets = pellets;
		return this;
	}

	/** Rounds in a full clip, and the ticks a reload takes (20 ticks = 1 second). */
	private GunStats clip(int clip, int reloadTicks) {
		this.clip = clip;
		this.reloadTicks = reloadTicks;
		return this;
	}

	/** Loads one round at a time, and firing interrupts it. The reload time is then per round. */
	private GunStats loadsSingly() {
		this.loadsSingly = true;
		return this;
	}

	/** Minimum ticks between shots, and whether holding the trigger keeps firing. */
	private GunStats timing(int fireInterval, boolean automatic) {
		this.fireInterval = fireInterval;
		this.automatic = automatic;
		return this;
	}

	/** Ticks the barrels must turn before the first shot. */
	private GunStats spinUp(int ticks) {
		this.spinUp = ticks;
		return this;
	}

	/** Range in blocks, and random aim error in degrees when firing from the hip. */
	private GunStats reach(double range, float spread) {
		this.range = range;
		this.spread = spread;
		return this;
	}

	private GunStats scoped() {
		this.scoped = true;
		return this;
	}

	private GunStats noAiming() {
		this.aims = false;
		return this;
	}

	/** Share of walking speed lost just by holding the gun. */
	private GunStats slows(float slowdown) {
		this.slowdown = slowdown;
		return this;
	}

	private GunStats recoil(float climb, float sway, float kick) {
		this.recoil = new Recoil(climb * RECOIL_INTENSITY, sway * RECOIL_INTENSITY, kick * RECOIL_INTENSITY);
		return this;
	}

	private GunStats durability(int durability) {
		this.durability = durability;
		return this;
	}

	private GunStats fires(Shot shot) {
		this.shot = shot;
		return this;
	}

	private GunStats ammoTag(TagKey<Item> tag) {
		this.ammoTag = tag;
		return this;
	}

	public boolean isAmmo(ItemStack stack) {
		return this.ammoTag != null ? stack.is(this.ammoTag) : stack.is(this.ammo.get());
	}

	public Item ammo() {
		return this.ammo.get();
	}

	public SoundEvent fireSound() {
		return this.fireSound.get();
	}

	public Shot shot() {
		return this.shot;
	}

	public float damage() {
		return this.damage;
	}

	public float headshotMultiplier() {
		return this.headshotMultiplier;
	}

	public int pellets() {
		return this.pellets;
	}

	public int clip() {
		return this.clip;
	}

	public int reloadTicks() {
		return this.reloadTicks;
	}

	public boolean isLoadedSingly() {
		return this.loadsSingly;
	}

	public int fireInterval() {
		return this.fireInterval;
	}

	public boolean automatic() {
		return this.automatic;
	}

	public int spinUp() {
		return this.spinUp;
	}

	public double range() {
		return this.range;
	}

	/** Aiming down the sights makes most guns three times as accurate, and a scope makes them perfect. */
	public float spread(boolean aiming) {
		return !aiming ? this.spread : this.scoped ? 0.0F : this.pellets > 1 ? this.spread * 0.75F : this.spread / 3.0F;
	}

	public boolean canAim() {
		return this.aims;
	}

	public boolean isScoped() {
		return this.scoped;
	}

	public float slowdown() {
		return this.slowdown;
	}

	public int durability() {
		return this.durability;
	}

	public Recoil recoil() {
		return this.recoil;
	}
}
