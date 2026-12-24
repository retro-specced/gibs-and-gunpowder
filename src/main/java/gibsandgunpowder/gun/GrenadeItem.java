package gibsandgunpowder.gun;

import gibsandgunpowder.projectile.Grenade;
import gibsandgunpowder.registry.ModEntities;
import gibsandgunpowder.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class GrenadeItem extends Item {
	private static final int COOLDOWN = 12;

	public GrenadeItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			Grenade grenade = new Grenade(ModEntities.GRENADE, level);
			grenade.setOwner(player);
			Vec3 look = player.getLookAngle();
			grenade.setPos(player.getEyePosition().add(look.scale(0.5)).add(0.0, -0.2, 0.0));
			grenade.shoot(look.x, look.y + 0.15, look.z, Grenade.SPEED, 1.0F);
			serverLevel.addFreshEntity(grenade);
			level.playSound(null, player, ModSounds.GRENADE_THROW, SoundSource.PLAYERS, 0.8F, 0.8F);
		}

		player.getCooldowns().addCooldown(stack, COOLDOWN);
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}
}
