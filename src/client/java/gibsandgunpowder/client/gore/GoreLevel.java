package gibsandgunpowder.client.gore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import gibsandgunpowder.GibsAndGunpowder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;

/** How gory this player wants the game to look. It's their own setting, so it never affects anyone else. */
public enum GoreLevel {
	OFF(0.0F, false),
	MILD(0.35F, false),
	COMICAL(1.0F, true),
	RIDICULOUS(2.5F, true);

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("gibs_and_gunpowder_gore.txt");
	private static GoreLevel current = COMICAL;

	/** Multiplies the amount of blood. */
	final float amount;
	/** Whether mobs can burst into pieces. */
	final boolean gibs;

	GoreLevel(float amount, boolean gibs) {
		this.amount = amount;
		this.gibs = gibs;
	}

	public static GoreLevel current() {
		return current;
	}

	private String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	private Component label() {
		return Component.translatable("commands.gibs_and_gunpowder.gore." + this.id());
	}

	public static void initialize() {
		load();
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
			var command = ClientCommands.literal("gore").executes(run -> {
				run.getSource().sendFeedback(Component.translatable("commands.gibs_and_gunpowder.gore.current", current.label()));
				return 1;
			});
			for (GoreLevel level : values()) {
				command.then(ClientCommands.literal(level.id()).executes(run -> {
					set(level);
					run.getSource().sendFeedback(Component.translatable("commands.gibs_and_gunpowder.gore.set", level.label()));
					return 1;
				}));
			}

			dispatcher.register(command);
		});
	}

	public static void set(GoreLevel level) {
		current = level;
		if (level == OFF) {
			GoreManager.clear();
		}

		try {
			Files.writeString(FILE, level.id());
		} catch (IOException e) {
			GibsAndGunpowder.LOGGER.warn("Couldn't save the gore setting", e);
		}
	}

	private static void load() {
		if (!Files.exists(FILE)) {
			return;
		}

		try {
			current = valueOf(Files.readString(FILE).trim().toUpperCase(Locale.ROOT));
		} catch (IOException | IllegalArgumentException e) {
			GibsAndGunpowder.LOGGER.warn("Couldn't read the gore setting, so using the default", e);
		}
	}
}
