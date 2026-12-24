package gibsandgunpowder.dev;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import gibsandgunpowder.gun.GunItem;
import gibsandgunpowder.registry.ModItems;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A sealed firing range for trying weapons out, reached with the /gibs command. It sits high above
 * the world's origin and is made of blocks that no weapon here can break.
 */
public final class TestRoom {
	private static final int WIDTH = 33;
	private static final int LENGTH = 56;
	private static final int HEIGHT = 11;
	private static final int BELOW_SKY = 20;
	private static final int RESPAWN_TICKS = 60;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
	private static final List<EntityType<? extends Mob>> FRONT_ROW = List.of(
			EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.CREEPER, EntityTypes.SPIDER, EntityTypes.ENDERMAN, EntityTypes.PIGLIN, EntityTypes.PILLAGER, EntityTypes.VILLAGER
	);
	private static final List<EntityType<? extends Mob>> BACK_ROW = List.of(
			EntityTypes.COW, EntityTypes.PIG, EntityTypes.SHEEP, EntityTypes.CHICKEN, EntityTypes.SLIME, EntityTypes.SNOW_GOLEM, EntityTypes.IRON_GOLEM, EntityTypes.HUSK
	);

	private static final List<Item> GUNMEN = List.of(
			Items.CROSSBOW, ModItems.PISTOL, Items.CROSSBOW, ModItems.SMG, ModItems.PUMP_SHOTGUN, Items.CROSSBOW, ModItems.ASSAULT_RIFLE, Items.CROSSBOW
	);
	private static final List<Item> PIGLIN_GUNMEN = List.of(
			Items.CROSSBOW, ModItems.REVOLVER, Items.GOLDEN_SWORD, ModItems.PUMP_SHOTGUN, ModItems.ROCKET_LAUNCHER, Items.GOLDEN_SWORD, ModItems.REVOLVER, Items.CROSSBOW
	);

	private record Origin(ServerLevel level, Vec3 position, float yaw, float pitch, GameType mode) {
	}

	private static final class Target {
		final EntityType<? extends Mob> type;
		final Vec3 home;
		@Nullable Mob mob;
		int goneFor;

		final @Nullable Item weapon;

		Target(EntityType<? extends Mob> type, Vec3 home, @Nullable Item weapon) {
			this.type = type;
			this.home = home;
			this.weapon = weapon;
		}
	}

	private static final Map<UUID, Origin> ORIGINS = new HashMap<>();
	private static final List<Target> TARGETS = new ArrayList<>();
	private static boolean awake;
	/** Fighting armed pillagers, who come back as a group once every one of them is dead. */
	private static boolean gunfight;

	private TestRoom() {
	}

	public static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
				Commands.literal("gibs").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).then(
						Commands.literal("testroom")
								.executes(command -> enter(command.getSource()))
								.then(Commands.literal("reset").executes(command -> reset(command.getSource())))
								.then(Commands.literal("awake").executes(command -> setAwake(command.getSource(), true)))
								.then(Commands.literal("asleep").executes(command -> setAwake(command.getSource(), false)))
								.then(Commands.literal("gunmen").executes(command -> gunfight(command.getSource(), EntityTypes.PILLAGER, GUNMEN)))
								.then(Commands.literal("piglins").executes(command -> gunfight(command.getSource(), EntityTypes.PIGLIN, PIGLIN_GUNMEN)))
								.then(Commands.literal("dark").executes(command -> setLights(command.getSource(), false)))
								.then(Commands.literal("light").executes(command -> setLights(command.getSource(), true)))
								.then(Commands.literal("leave").executes(command -> leave(command.getSource())))
				)
		));
		ServerTickEvents.END_SERVER_TICK.register(TestRoom::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ORIGINS.clear();
			TARGETS.clear();
			awake = false;
			gunfight = false;
		});
	}

	private static BlockPos corner(ServerLevel level) {
		return new BlockPos(0, level.getMaxY() - BELOW_SKY, 0);
	}

	private static AABB bounds(ServerLevel level) {
		BlockPos corner = corner(level);
		return AABB.encapsulatingFullBlocks(corner, corner.offset(WIDTH - 1, HEIGHT - 1, LENGTH - 1));
	}

	/** The floor's corners are a block players can't collect, so finding all four means the room is ours. */
	private static boolean isBuilt(ServerLevel level) {
		BlockPos corner = corner(level);
		for (BlockPos pos : List.of(corner, corner.offset(WIDTH - 1, 0, 0), corner.offset(0, 0, LENGTH - 1), corner.offset(WIDTH - 1, 0, LENGTH - 1))) {
			if (!level.getBlockState(pos).is(Blocks.REINFORCED_DEEPSLATE)) {
				return false;
			}
		}

		return true;
	}

	private static Iterable<BlockPos> allBlocks(ServerLevel level) {
		BlockPos corner = corner(level);
		return BlockPos.betweenClosed(corner, corner.offset(WIDTH - 1, HEIGHT - 1, LENGTH - 1));
	}

	private static boolean isEmpty(ServerLevel level) {
		for (BlockPos pos : allBlocks(level)) {
			if (!level.getBlockState(pos).isAir()) {
				return false;
			}
		}

		return true;
	}

	private static int enter(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = source.getServer().overworld();
		boolean built = isBuilt(level);
		if (!built && !isEmpty(level)) {
			source.sendFailure(Component.translatable("commands.gibs_and_gunpowder.testroom.blocked", corner(level).toShortString()));
			return 0;
		}

		if (!built || TARGETS.isEmpty()) {
			build(level);
		}

		if (!bounds(level).contains(player.position()) || player.level() != level) {
			ORIGINS.put(player.getUUID(), new Origin(player.level(), player.position(), player.getYRot(), player.getXRot(), player.gameMode()));
		}

		player.setGameMode(GameType.CREATIVE);
		BlockPos corner = corner(level);
		player.teleportTo(level, corner.getX() + WIDTH / 2.0, corner.getY() + 1.0, corner.getZ() + 4.0, Set.of(), 0.0F, 0.0F, true);
		fillChest(level);
		boolean gaveAll = giveWeapons(player);
		source.sendSuccess(() -> Component.translatable("commands.gibs_and_gunpowder.testroom.entered"), false);
		if (!gaveAll) {
			source.sendSuccess(() -> Component.translatable("commands.gibs_and_gunpowder.testroom.inventory_full"), false);
		}

		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			source.sendFailure(Component.translatable("commands.gibs_and_gunpowder.testroom.peaceful"));
		}

		return 1;
	}

	private static int reset(CommandSourceStack source) {
		ServerLevel level = source.getServer().overworld();
		if (!isBuilt(level)) {
			source.sendFailure(Component.translatable("commands.gibs_and_gunpowder.testroom.missing"));
			return 0;
		}

		gunfight = false;
		awake = false;
		build(level);
		source.sendSuccess(() -> Component.translatable("commands.gibs_and_gunpowder.testroom.reset"), false);
		return 1;
	}

	private static int setAwake(CommandSourceStack source, boolean nowAwake) {
		if (TARGETS.isEmpty()) {
			source.sendFailure(Component.translatable("commands.gibs_and_gunpowder.testroom.missing"));
			return 0;
		}

		awake = nowAwake;
		// Everything in the room, not just the targets, so the pieces of a split slime are included.
		ServerLevel level = source.getServer().overworld();
		level.getEntitiesOfClass(Mob.class, bounds(level)).forEach(mob -> mob.setNoAi(!nowAwake));

		source.sendSuccess(() -> Component.translatable("commands.gibs_and_gunpowder.testroom." + (nowAwake ? "awake" : "asleep")), false);
		return 1;
	}

	/** Swaps the targets for a band of pillagers or piglins, half of them armed, with cover to hide behind. */
	private static int gunfight(CommandSourceStack source, EntityType<? extends Mob> type, List<Item> weapons) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = source.getServer().overworld();
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			source.sendFailure(Component.translatable("commands.gibs_and_gunpowder.testroom.peaceful"));
			return 0;
		}

		if (enter(source) == 0) {
			return 0;
		}

		build(level);
		clearEntities(level);
		TARGETS.clear();
		BlockPos corner = corner(level);
		for (int[] cover : new int[][] {{6, 10}, {15, 13}, {24, 10}, {10, 20}, {20, 20}}) {
			BlockPos start = corner.offset(cover[0], 1, cover[1]);
			for (BlockPos pos : BlockPos.betweenClosed(start, start.offset(2, 1, 0))) {
				level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), FLAGS);
			}
		}

		awake = true;
		gunfight = true;
		for (int i = 0; i < weapons.size(); i++) {
			double x = corner.getX() + WIDTH / 2.0 + (i - (weapons.size() - 1) / 2.0) * 3.0;
			Target target = new Target(type, new Vec3(x, corner.getY() + 1.0, corner.getZ() + (type == EntityTypes.PIGLIN ? 17.5 : 32.5)), weapons.get(i));
			TARGETS.add(target);
			spawn(level, target);
		}

		player.setGameMode(GameType.SURVIVAL);
		player.setHealth(player.getMaxHealth());
		source.sendSuccess(() -> Component.translatable("commands.gibs_and_gunpowder.testroom.gunmen"), false);
		return 1;
	}

	private static int setLights(CommandSourceStack source, boolean on) {
		ServerLevel level = source.getServer().overworld();
		if (!isBuilt(level)) {
			source.sendFailure(Component.translatable("commands.gibs_and_gunpowder.testroom.missing"));
			return 0;
		}

		BlockPos corner = corner(level);
		for (BlockPos pos : allBlocks(level)) {
			Block now = level.getBlockState(pos).getBlock();
			if (isLight(corner, pos) && (now == Blocks.LIGHT || now == Blocks.AIR)) {
				level.setBlock(pos, (on ? Blocks.LIGHT : Blocks.AIR).defaultBlockState(), FLAGS);
			}
		}

		source.sendSuccess(() -> Component.translatable("commands.gibs_and_gunpowder.testroom." + (on ? "light" : "dark")), false);
		return 1;
	}

	private static boolean isLight(BlockPos corner, BlockPos pos) {
		int y = pos.getY() - corner.getY();
		return (pos.getX() - corner.getX()) % 5 == 1 && (pos.getZ() - corner.getZ()) % 5 == 1 && (y == 2 || y == 7);
	}

	private static int leave(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = source.getServer().overworld();
		boolean inside = player.level() == level && bounds(level).contains(player.position());
		if (!inside || !isBuilt(level)) {
			source.sendFailure(Component.translatable("commands.gibs_and_gunpowder.testroom.not_inside"));
			return 0;
		}

		Origin origin = ORIGINS.remove(player.getUUID());
		if (origin == null) {
			// The game was restarted while they were in here, so the best guess is the world's spawn point.
			Vec3 spawn = Vec3.atBottomCenterOf(level.getRespawnData().pos());
			origin = new Origin(level, spawn, 0.0F, 0.0F, player.gameMode());
		}

		player.teleportTo(origin.level, origin.position.x, origin.position.y, origin.position.z, Set.of(), origin.yaw, origin.pitch, true);
		player.setGameMode(origin.mode);
		player.resetFallDistance();
		if (level.getEntitiesOfClass(Player.class, bounds(level)).isEmpty()) {
			emptyChest(level);
			clearEntities(level);
			TARGETS.clear();
			awake = false;
			gunfight = false;
			for (BlockPos pos : allBlocks(level)) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
			}
		}

		source.sendSuccess(() -> Component.translatable("commands.gibs_and_gunpowder.testroom.left"), false);
		return 1;
	}

	private static void clearEntities(ServerLevel level) {
		for (Entity entity : level.getEntitiesOfClass(Entity.class, bounds(level), entity -> !(entity instanceof Player))) {
			entity.discard();
		}
	}

	private static void build(ServerLevel level) {
		emptyChest(level);
		clearEntities(level);
		BlockPos corner = corner(level);
		for (BlockPos pos : allBlocks(level)) {
			int x = pos.getX() - corner.getX();
			int y = pos.getY() - corner.getY();
			int z = pos.getZ() - corner.getZ();
			boolean shell = x == 0 || y == 0 || z == 0 || x == WIDTH - 1 || y == HEIGHT - 1 || z == LENGTH - 1;
			boolean light = isLight(corner, pos);
			boolean marker = y == 0 && (x == 0 || x == WIDTH - 1) && (z == 0 || z == LENGTH - 1);
			// Bedrock is plain enough to show blood, and no explosion can break it.
			Block block = marker ? Blocks.REINFORCED_DEEPSLATE : shell ? Blocks.BEDROCK : light ? Blocks.LIGHT : Blocks.AIR;
			level.setBlock(pos, block.defaultBlockState(), FLAGS);
		}

		// Things to blow up, along the side walls behind the back row.
		pile(level, corner.offset(2, 1, 36), Blocks.STONE);
		pile(level, corner.offset(2, 1, 44), Blocks.DIRT);
		pile(level, corner.offset(WIDTH - 7, 1, 36), Blocks.OAK_PLANKS);
		pile(level, corner.offset(WIDTH - 7, 1, 44), Blocks.GLASS);

		TARGETS.clear();
		fillChest(level);
		addRow(corner, FRONT_ROW, 15);
		addRow(corner, BACK_ROW, 25);
		addRow(corner, List.of(EntityTypes.ZOMBIE, EntityTypes.ZOMBIE, EntityTypes.ZOMBIE), 50);
		TARGETS.forEach(target -> spawn(level, target));
	}

	private static void pile(ServerLevel level, BlockPos start, Block block) {
		for (BlockPos pos : BlockPos.betweenClosed(start, start.offset(4, 3, 4))) {
			level.setBlock(pos, block.defaultBlockState(), FLAGS);
		}
	}

	private static void addRow(BlockPos corner, List<EntityType<? extends Mob>> types, int distance) {
		double spacing = (double) (WIDTH - 1) / types.size();
		for (int i = 0; i < types.size(); i++) {
			// Filled from the player's left, which is the high end of x when facing south.
			double x = WIDTH - 0.5 - spacing * (i + 0.5);
			TARGETS.add(new Target(types.get(i), new Vec3(corner.getX() + x, corner.getY() + 1.0, corner.getZ() + distance + 0.5), null));
		}
	}

	private static void spawn(ServerLevel level, Target target) {
		target.goneFor = 0;
		target.mob = null;
		Mob mob = target.type.create(level, EntitySpawnReason.COMMAND);
		if (mob == null) {
			return;
		}

		mob.snapTo(target.home.x, target.home.y, target.home.z, 180.0F, 0.0F);
		mob.setYBodyRot(180.0F);
		mob.setYHeadRot(180.0F);
		mob.setPersistenceRequired();
		mob.setNoAi(!awake);
		if (mob instanceof Slime slime) {
			slime.setSize(2, true);
		} else if (mob instanceof AbstractPiglin piglin) {
			piglin.setImmuneToZombification(true);
		}

		if (target.weapon != null) {
			mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(target.weapon));
		} else if (target.type == EntityTypes.SKELETON) {
			mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		} else if (target.type == EntityTypes.PILLAGER) {
			mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
		}

		level.addFreshEntity(mob);
		target.mob = mob;
	}

	private static void tick(MinecraftServer server) {
		if (TARGETS.isEmpty()) {
			return;
		}

		ServerLevel level = server.overworld();
		// Nobody inside means the chunks may be unloaded, which isn't the same as the mobs being dead.
		if (level.getEntitiesOfClass(Player.class, bounds(level)).isEmpty()) {
			return;
		}

		if (gunfight && server.getTickCount() % 20 == 0) {
			sendAfterPlayers(level);
		}

		if (gunfight && TARGETS.stream().anyMatch(target -> target.mob != null && !target.mob.isRemoved())) {
			return;
		}

		for (Target target : TARGETS) {
			if ((target.mob == null || target.mob.isRemoved()) && ++target.goneFor >= RESPAWN_TICKS) {
				spawn(level, target);
			}
		}
	}

	/** Just ahead of where players arrive, on their left. */
	private static BlockPos chest(ServerLevel level) {
		return corner(level).offset(WIDTH / 2 + 3, 1, 7);
	}

	/** One of everything, topped up on every visit, for players whose inventory is already full. */
	private static void fillChest(ServerLevel level) {
		BlockPos pos = chest(level);
		if (!level.getBlockState(pos).is(Blocks.CHEST)) {
			level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), FLAGS);
		}

		if (level.getBlockEntity(pos) instanceof Container chest) {
			chest.clearContent();
			List<ItemStack> kit = kit();
			for (int slot = 0; slot < Math.min(kit.size(), chest.getContainerSize()); slot++) {
				chest.setItem(slot, kit.get(slot));
			}
		}
	}

	/** Emptied before it's removed, or its contents would spill onto the floor. */
	private static void emptyChest(ServerLevel level) {
		if (isBuilt(level) && level.getBlockEntity(chest(level)) instanceof Container chest) {
			chest.clearContent();
		}
	}

	private static List<ItemStack> kit() {
		List<ItemStack> kit = new ArrayList<>();
		for (GunItem gun : ModItems.GUNS) {
			ItemStack stack = new ItemStack(gun);
			GunItem.setLoaded(stack, gun.stats().clip());
			kit.add(stack);
		}

		ModItems.GEAR.forEach(gear -> kit.add(new ItemStack(gear)));
		kit.add(new ItemStack(ModItems.HAND_GRENADE, 16));
		for (Item ammo : List.of(ModItems.LIGHT_ROUND, ModItems.HEAVY_ROUND, ModItems.SHOTGUN_SHELL, ModItems.ROCKET, Items.EGG, Items.REDSTONE)) {
			kit.add(new ItemStack(ammo, ammo.getDefaultInstance().getMaxStackSize()));
		}

		return kit;
	}

	/** Pillagers who haven't spotted anyone would otherwise wander about behind the cover. */
	private static void sendAfterPlayers(ServerLevel level) {
		for (Target target : TARGETS) {
			if (target.mob instanceof Pillager pillager && pillager.isAlive() && pillager.getTarget() == null) {
				pillager.setTarget(level.getNearestPlayer(pillager.getX(), pillager.getY(), pillager.getZ(), LENGTH, entity -> entity instanceof Player player && player.isAlive() && !player.hasInfiniteMaterials() && !player.isSpectator()));
			}
		}
	}

	/** Adds whatever the player doesn't already have, without ever replacing their own items. */
	private static boolean giveWeapons(ServerPlayer player) {
		boolean gaveAll = true;
		for (ItemStack stack : kit()) {
			gaveAll &= giveIfMissing(player, stack);
		}

		return gaveAll;
	}

	private static boolean giveIfMissing(ServerPlayer player, ItemStack stack) {
		if (player.getInventory().countItem(stack.getItem()) > 0) {
			return true;
		}

		// Creative players' full inventories swallow items silently, so check for a gap first.
		return player.getInventory().getFreeSlot() >= 0 && player.getInventory().add(stack);
	}
}
