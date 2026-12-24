package gibsandgunpowder.registry;

import gibsandgunpowder.GibsAndGunpowder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
	public static final SimpleParticleType MUZZLE_FLASH = register("muzzle_flash");
	public static final SimpleParticleType GLINT = register("glint");
	public static final SimpleParticleType BLOOD_DROP = register("blood_drop");
	public static final SimpleParticleType BONE_SHARD = register("bone_shard");
	public static final SimpleParticleType BOLT = register("bolt");

	private ModParticles() {
	}

	private static SimpleParticleType register(String name) {
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, GibsAndGunpowder.id(name), FabricParticleTypes.simple());
	}

	public static void initialize() {
	}
}
