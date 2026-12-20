package net.paperstream;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Startet die JVM einmal neu, wenn speichersparende Flags fehlen und der Host keine eigenen Flags erlaubt
public final class Relauncher {

    private static final String[][] FLAGS = {
        {"UseCompactObjectHeaders", "-XX:+UseCompactObjectHeaders"},
        {"UseStringDeduplication", "-XX:+UseStringDeduplication"},
    };

    private Relauncher() {
    }

    public static boolean relaunchIfNeeded(final String[] args) {
        // standardmaessig aus, der zweite Prozess kostet ~90 MB; an per -Dpaperstream.relaunch=true oder Datei paperstream.relaunch
        final boolean zgc = zgcWanted();
        final boolean wanted = zgc || Boolean.getBoolean("paperstream.relaunch") || new java.io.File("paperstream.relaunch").exists();
        if (!wanted || System.getProperty("paperstream.relaunched") != null) {
            return false;
        }
        try {
            final List<String> missing = missingFlags();
            final boolean switchGc = zgc && !usesZgc() && !ownGcFlag();
            if (switchGc) {
                missing.add("-XX:+UseZGC");
                if (!ownXmx()) {
                    missing.add("-Xmx" + zgcMaxGb() + "G");
                }
            }
            final List<String> aot = aotFlags();
            missing.addAll(aot);
            if (missing.isEmpty()) {
                return false;
            }
            final Optional<String> java = ProcessHandle.current().info().command();
            final String command = System.getProperty("sun.java.command", "");
            if (java.isEmpty() || command.isBlank()) {
                return false;
            }
            final List<String> cmd = new ArrayList<>();
            cmd.add(java.get());
            for (final String arg : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
                // G1-Flags vom Host stoeren ZGC
                if (switchGc && arg.startsWith("-XX:") && (arg.contains("G1") || arg.contains("MaxGCPauseMillis") || arg.contains("ParallelRefProcEnabled") || (arg.contains("RAMPercentage") && !ownXmx()))) {
                    continue;
                }
                cmd.add(arg);
            }
            cmd.addAll(missing);
            cmd.add("-Dpaperstream.relaunched=true");
            final String main = command.split(" ", 2)[0];
            if (main.endsWith(".jar")) {
                cmd.add("-jar");
                cmd.add(main);
            } else {
                cmd.add("-cp");
                cmd.add(System.getProperty("java.class.path"));
                cmd.add(main);
            }
            cmd.addAll(List.of(args));

            System.out.println("[PaperStream] Restarting the JVM with " + String.join(" ", missing) + " (memory, startup, garbage collector). Turned on by -Dpaperstream.relaunch=true or a file named paperstream.relaunch next to the jar.");
            final Process child = new ProcessBuilder(cmd).inheritIO().start();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                if (child.isAlive()) {
                    child.destroy();
                    try {
                        child.waitFor();
                    } catch (final InterruptedException ignored) {
                    }
                }
            }, "PaperStream relaunch shutdown"));
            System.gc();
            System.exit(child.waitFor());
            return true;
        } catch (final Throwable t) {
            System.out.println("[PaperStream] Could not restart the JVM with memory flags, starting normally: " + t);
            return false;
        }
    }

    // liest memory.garbage-collector aus paperstream.yml, bevor die Config geladen ist
    private static boolean zgcWanted() {
        if ("zgc".equalsIgnoreCase(System.getProperty("paperstream.gc", ""))) {
            return true;
        }
        try {
            final java.nio.file.Path file = java.nio.file.Path.of("paperstream.yml");
            if (!java.nio.file.Files.exists(file)) {
                return false;
            }
            for (final String line : java.nio.file.Files.readAllLines(file)) {
                final String trimmed = line.trim();
                if (trimmed.startsWith("garbage-collector:")) {
                    return trimmed.substring("garbage-collector:".length()).replace("'", "").replace("\"", "").trim().equalsIgnoreCase("zgc");
                }
            }
        } catch (final Exception ignored) {
        }
        return false;
    }

    private static boolean ownXmx() {
        return ManagementFactory.getRuntimeMXBean().getInputArguments().stream().anyMatch(a -> a.startsWith("-Xmx") || a.startsWith("-XX:MaxHeapSize"));
    }

    // harte Grenze, sonst nimmt ZGC fast den ganzen Rechner
    private static int zgcMaxGb() {
        int gb = 8;
        try {
            for (final String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of("paperstream.yml"))) {
                final String s = line.trim();
                if (s.startsWith("zgc-max-gb:")) {
                    gb = Integer.parseInt(s.substring("zgc-max-gb:".length()).trim());
                }
            }
        } catch (final Exception ignored) {
        }
        return Math.max(1, gb);
    }

    private static boolean usesZgc() {
        try {
            return Boolean.parseBoolean(ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).getVMOption("UseZGC").getValue());
        } catch (final IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean ownGcFlag() {
        return ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
            .anyMatch(a -> a.startsWith("-XX:+Use") && a.endsWith("GC") && !a.equals("-XX:+UseG1GC"));
    }

    // Java-25-AOT-Cache: erster Start nimmt auf, danach schneller; neu bei Jar-, Java- oder Flag-Wechsel
    private static List<String> aotFlags() {
        final List<String> input = ManagementFactory.getRuntimeMXBean().getInputArguments();
        if (input.stream().anyMatch(a -> a.startsWith("-XX:AOTCache") || a.startsWith("-XX:AOTMode"))) {
            return new ArrayList<>();
        }
        try {
            ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).getVMOption("AOTCacheOutput");
        } catch (final IllegalArgumentException unsupported) {
            return new ArrayList<>();
        }
        try {
            final java.nio.file.Path cache = java.nio.file.Path.of("paperstream.aot");
            final java.nio.file.Path flags = java.nio.file.Path.of("paperstream.aot.flags");
            final String jar = System.getProperty("sun.java.command", "").split(" ", 2)[0];
            final java.io.File jarFile = new java.io.File(jar);
            final String sig = System.getProperty("java.home") + " " + System.getProperty("java.vm.version") + " " + jarFile.length() + " " + jarFile.lastModified() + " " + String.join(" ", input);
            final List<String> out = new ArrayList<>();
            if (java.nio.file.Files.exists(cache) && java.nio.file.Files.exists(flags) && sig.equals(java.nio.file.Files.readString(flags))) {
                out.add("-XX:AOTCache=" + cache);
            } else {
                java.nio.file.Files.deleteIfExists(cache);
                java.nio.file.Files.writeString(flags, sig);
                out.add("-XX:AOTCacheOutput=" + cache);
                System.out.println("[PaperStream] Recording the Java startup cache during this run, the next start will be faster.");
            }
            return out;
        } catch (final Exception e) {
            return new ArrayList<>();
        }
    }

    private static List<String> missingFlags() {
        final HotSpotDiagnosticMXBean bean = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        final List<String> missing = new ArrayList<>();
        for (final String[] flag : FLAGS) {
            try {
                if (!Boolean.parseBoolean(bean.getVMOption(flag[0]).getValue())) {
                    missing.add(flag[1]);
                }
            } catch (final IllegalArgumentException unsupported) {
                // Flag gibt es in dieser Java-Version nicht
            }
        }
        return missing;
    }
}
