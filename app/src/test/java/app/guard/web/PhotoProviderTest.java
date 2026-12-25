package app.guard.web;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.junit.Test;

public class PhotoProviderTest {
    @Test public void onlyCopiesCanBeRead() throws Exception {
        File base = Files.createTempDirectory("dol").toFile();
        File folder = new File(base, "photos"); assertTrue(folder.mkdir());
        String name = UUID.randomUUID() + ".jpg";
        Files.write(new File(folder, name).toPath(), new byte[]{1});
        Files.write(new File(base, "secret").toPath(), new byte[]{1});
        Files.write(new File(folder, "other.jpg").toPath(), new byte[]{1});
        assertEquals(name, PhotoProvider.find(folder, List.of(name)).getName());
        for (List<String> bad : List.of(List.<String>of(), List.of("../secret"), List.of("..", "secret"), List.of("other.jpg"), List.of(""), List.of("."), List.of(name, name),
                List.of(UUID.randomUUID() + ".jpg"), List.of(name + "/../../secret"), List.of(name + "\n"))) {
            try { PhotoProvider.find(folder, bad); fail(bad.toString()); } catch (FileNotFoundException e) { /* right */ }
        }
        PhotoCopy.deleteAll(folder);
        assertEquals(0, folder.list().length);
        PhotoCopy.deleteAll(new File(base, "missing"));
    }
}
