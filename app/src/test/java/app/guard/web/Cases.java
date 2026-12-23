package app.guard.web;

import java.nio.file.*;
import java.util.*;

/** Counts different cases: the same name twice is an error. All failures are shown, not only the first. */
final class Cases implements AutoCloseable {
    interface Check { boolean ok() throws Exception; }

    private final String group;
    private final Set<String> names = new LinkedHashSet<>();
    private final List<String> bad = new ArrayList<>();

    Cases(String group) { this.group = group; }

    void is(String name, Check c) {
        if (!names.add(name)) throw new IllegalStateException("same case twice: " + name);
        try { if (!c.ok()) bad.add(name); } catch (Exception | Error e) { bad.add(name + " (" + e + ")"); }
    }

    @Override public void close() throws Exception {
        Files.createDirectories(Path.of("build/cases"));
        Files.write(Path.of("build/cases", group + ".txt"), new ArrayList<>(names).stream().map(n -> n.replaceAll("\\p{C}|\\p{Cs}", ".")).collect(java.util.stream.Collectors.toList()));
        if (!bad.isEmpty()) throw new AssertionError(group + ": " + bad.size() + " of " + names.size() + " failed\n" + String.join("\n", bad));
    }
}
