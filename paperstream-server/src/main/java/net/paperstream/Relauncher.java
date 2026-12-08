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
        final boolean wanted = Boolean.getBoolean("paperstream.relaunch") || new java.io.File("paperstream.relaunch").exists();
        if (!wanted || System.getProperty("paperstream.relaunched") != null) {
            return false;
        }
        try {
            final List<String> missing = missingFlags();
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
            cmd.addAll(ManagementFactory.getRuntimeMXBean().getInputArguments());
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

            System.out.println("[PaperStream] Restarting the JVM with " + String.join(" ", missing) + " to use less memory. Turned on by -Dpaperstream.relaunch=true or a file named paperstream.relaunch next to the jar.");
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
