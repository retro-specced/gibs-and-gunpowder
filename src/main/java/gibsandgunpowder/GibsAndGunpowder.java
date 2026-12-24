package gibsandgunpowder;

import gibsandgunpowder.combat.Gore;
import gibsandgunpowder.dev.TestRoom;
import gibsandgunpowder.gear.NightVision;
import gibsandgunpowder.gun.GunController;
import gibsandgunpowder.loot.LootAdditions;
import gibsandgunpowder.network.GunNetworking;
import gibsandgunpowder.registry.ModComponents;
import gibsandgunpowder.registry.ModEntities;
import gibsandgunpowder.registry.ModItems;
import gibsandgunpowder.registry.ModParticles;
import gibsandgunpowder.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GibsAndGunpowder implements ModInitializer {
	public static final String MOD_ID = "gibs_and_gunpowder";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModComponents.initialize();
		ModSounds.initialize();
		ModParticles.initialize();
		ModEntities.initialize();
		ModItems.initialize();
		GunNetworking.initialize();
		GunController.initialize();
		Gore.initialize();
		NightVision.initialize();
		LootAdditions.initialize();
		TestRoom.initialize();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
