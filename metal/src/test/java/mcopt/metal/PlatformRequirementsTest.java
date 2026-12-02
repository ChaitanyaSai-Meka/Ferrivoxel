package mcopt.metal;
public final class PlatformRequirementsTest {
    public static void main(String[] args) {
        for (String version : new String[]{"15.0", "15.8.1", "16.0", "26.0", "26.1"})
            for (String arch : new String[]{"arm64", "aarch64"})
                if (PlatformRequirements.problem("Mac OS X", arch, version) != null) throw new AssertionError(version);
        for (String version : new String[]{"14.8", "13.0", "", "unknown"})
            if (PlatformRequirements.problem("Mac OS X", "arm64", version) == null) throw new AssertionError(version);
        if (PlatformRequirements.problem("Mac OS X", "x86_64", "15.8.1") == null) throw new AssertionError("Rosetta");
        if (PlatformRequirements.problem("Linux", "aarch64", "26.0") == null) throw new AssertionError("Linux");
        System.out.println("PASS: macOS 15.8.1 accepted; older macOS, non-Mac and Intel Java rejected");
    }
}
