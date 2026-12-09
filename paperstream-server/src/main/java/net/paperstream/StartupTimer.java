package net.paperstream;

import com.mojang.logging.LogUtils;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;

// Misst die Startphasen, damit Admins und wir sehen, wo die Sekunden hingehen
public final class StartupTimer {

    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final long JVM_START = ManagementFactory.getRuntimeMXBean().getStartTime();
    private static final List<String> NAMES = new ArrayList<>();
    private static final List<Long> TIMES = new ArrayList<>();

    private StartupTimer() {
    }

    public static synchronized void mark(final String phase) {
        NAMES.add(phase);
        TIMES.add(System.currentTimeMillis());
    }

    public static synchronized void report() {
        mark("done");
        final StringBuilder out = new StringBuilder("Startup ").append(ms(TIMES.getLast() - JVM_START)).append(" since JVM start:");
        long last = JVM_START;
        for (int i = 0; i < NAMES.size(); i++) {
            out.append(' ').append(NAMES.get(i)).append(' ').append(ms(TIMES.get(i) - last)).append(',');
            last = TIMES.get(i);
        }
        out.setLength(out.length() - 1);
        LOGGER.info(out.toString());
    }

    private static String ms(final long ms) {
        return String.format(java.util.Locale.ROOT, "%.2fs", ms / 1000.0D);
    }
}
