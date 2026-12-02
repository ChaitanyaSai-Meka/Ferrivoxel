package mcopt.metal;

/** M3 Lab revision 3: macOS 15 deployment policy, separate from GUI reporting for regression tests. */
final class PlatformRequirements {
    private PlatformRequirements() {}
    static String problem(String os, String arch, String version) {
        if (!os.startsWith("Mac")) return "It needs an Apple Silicon Mac with macOS 15 or later; this computer runs " + os + ".";
        if (!arch.equals("aarch64") && !arch.equals("arm64"))
            return "It needs native Apple Silicon (arm64) Java; this Java is " + arch + ". Intel/Rosetta Java is unsupported.";
        try {
            int major = Integer.parseInt(version.split("\\.")[0]);
            if (major < 15) return "It needs macOS 15 or later; this Mac runs macOS " + version + ".";
        } catch (NumberFormatException e) {
            return "Cannot determine the macOS version from '" + version + "'. macOS 15 or later is required.";
        }
        return null;
    }
}
