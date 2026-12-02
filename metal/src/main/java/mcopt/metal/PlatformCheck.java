package mcopt.metal;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.impl.gui.FabricGuiEntry;
import net.fabricmc.loader.impl.gui.FabricStatusTree;
import net.fabricmc.loader.impl.util.Localization;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;

/**
 * Stops the launch, before any Metal class loads, on a machine the native library can't run on: it is arm64-only and
 * this experimental fork targets macOS 15 and later. The message goes to the log in one line and to Fabric's own error dialog (the one it
 * shows for a missing dependency), then the game exits. The dialog's title line doesn't wrap, so it gets only the short
 * "NAME can't run on this computer."; the reason and the fix go in its details area, one row each (rows wrap). A plain
 * exception from preLaunch would only show up as "A mod crashed on startup!" with the reason buried in a stack trace.
 * -Dmcopt.platformCheck.fake=linux (or x86_64, or a macOS version like 14.7) pretends to be that platform, to test the message.
 */
final class PlatformCheck {
	private PlatformCheck() {
	}

	static void run() {
		String os = System.getProperty("os.name", ""), arch = System.getProperty("os.arch", ""), version = System.getProperty("os.version", "");
		String fake = System.getProperty("mcopt.platformCheck.fake");
		if (fake != null) {
			if (fake.matches("[0-9.]+")) version = fake;
			else if (fake.equals("x86_64") || fake.equals("amd64")) arch = fake;
			else os = fake;
		}
		String problem = problem(os, arch, version);
		if (problem == null) return;
		String name = modName();
		String fix = "To play on this computer, remove the " + (name.equals("mcopt Metal") ? "mcopt-metal" : name) + " jar from the mods folder.";
		String message = name + " can't run here. " + problem + " " + fix;
		Log.error(LogCategory.GENERAL, message);
		try {
			FabricGuiEntry.displayError(name + " can't run on this computer.", null, tree -> details(tree, problem, fix, message), true); // exits the game
		} catch (Throwable t) {
			throw new IllegalStateException(message, t);
		}
		throw new IllegalStateException(message);
	}

	/**
	 * The dialog's details area: the reason and the fix in place of Fabric's "No further details available" row, and the
	 * "Copy error" button Fabric adds only when it builds the details itself (it copies the whole message, as logged).
	 */
	private static void details(FabricStatusTree tree, String problem, String fix, String message) {
		if (tree.tabs.isEmpty()) return;
		FabricStatusTree.FabricStatusNode node = tree.tabs.get(0).node;
		node.children.clear();
		node.addMessage(problem, FabricStatusTree.FabricTreeWarningLevel.ERROR);
		node.addMessage(fix, FabricStatusTree.FabricTreeWarningLevel.INFO);
		tree.addButton(Localization.format("gui.button.copyError"), FabricStatusTree.FabricBasicButtonType.CLICK_MANY).withClipboard(message);
	}

	/** The mod's name from its fabric.mod.json (what Fabric's own dialogs call it): builds differ ("mcopt", "mcopt Metal"). */
	private static String modName() {
		try {
			return FabricLoader.getInstance().getModContainer("mcopt-metal").map(c -> c.getMetadata().getName()).orElse("mcopt Metal");
		} catch (Throwable t) {
			return "mcopt Metal";
		}
	}

	private static String problem(String os, String arch, String version) {
		return PlatformRequirements.problem(os, arch, version);
	}
}
