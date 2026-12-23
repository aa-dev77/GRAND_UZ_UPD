package com.grand.uz.launcher.update;

import org.ini4j.Wini;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Both the game and the launcher use the app-specific external files directory. */
public final class GameCache {
    public static final String VERSION = "data/ver.txt";
    private static final String SETTINGS = "SAMP/settings.ini";
    private static final String[] REQUIRED = {"anim", "audio", "data", "models", "texdb"};
    private static final long RESERVE = 32L * 1024 * 1024;

    private GameCache() {}

    // CINFO.BIN stores model IDs. Reusing it after an IDE change can pass a
    // missing model to CBaseModelInfo::SetColModel during native startup.
    public static void prepareCollisionCache(File root) throws IOException {
        if (root == null) return;
        File cache = new File(root, "CINFO.BIN");
        if (!cache.isFile()) return;
        long built = cache.lastModified();
        for (String input : new String[]{VERSION, "texdb/SAMP.ide", "SAMP/gta.dat",
                "SAMP/vehicles.ide", "SAMP/peds.ide", "data/default.ide"}) {
            File source = new File(root, input);
            if (source.isFile() && source.lastModified() > built) {
                Files.move(cache.toPath(), new File(root, "CINFO.BIN.previous").toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
                return;
            }
        }
    }

    private static int readVersion(File file) {
        if (!file.isFile() || file.length() > 64) return 0;
        try {
            String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            text = text.replaceFirst("^\uFEFF", "").trim();
            return text.matches("[0-9]+") ? Integer.parseInt(text) : 0;
        } catch (IOException | NumberFormatException ignored) {
            return 0;
        }
    }

    public static int installedVersion(File root) {
        for (String path : REQUIRED) {
            if (!new File(root, path).isDirectory()) return 0;
        }
        if (!new File(root, SETTINGS).isFile()) return 0;
        return readVersion(new File(root, VERSION));
    }

    public static synchronized void install(File archive, File root, int target, int patchBase,
                                            String nickname) throws IOException {
        int installed = installedVersion(root);
        if (target <= 0 || target < installed || (patchBase != 0 && patchBase != installed)) {
            throw new IOException("Kesh versiyasi mos kelmadi.");
        }
        Path live = root.getCanonicalFile().toPath();
        Path work = Files.createDirectories(live.resolve("downloads"));
        Path staged = Files.createTempDirectory(work, "unpack-");
        try {
            List<Path> paths = extract(archive, staged, live);
            CacheDelta.expand(live, staged, paths, patchBase != 0);
            if (readVersion(staged.resolve(VERSION).toFile()) != target) {
                throw new IOException("ZIP ichidagi data/ver.txt API versiyasiga mos emas.");
            }
            if (patchBase == 0 && (installedVersion(staged.toFile()) != target || !Files.isRegularFile(staged.resolve("data/granduz2.id")) || !Files.isRegularFile(staged.resolve("texdb/uzcars/uzcars.dxt.dat")))) {
                throw new IOException("ZIP ichida to‘liq o‘yin fayllari topilmadi.");
            }
            // A patch may omit settings entirely. Preserve the player's existing preferences.
            File settings = staged.resolve(SETTINGS).toFile();
            if (settings.exists()) {
                Path previous = live.resolve(SETTINGS);
                if (installed > 0 && Files.isRegularFile(live.resolve("data/granduz2.id")) && Files.isRegularFile(previous)) {
                    Files.copy(previous, settings.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                Wini ini = new Wini(settings);
                ini.put("client", "name", nickname);
                ini.store();
            }
            commit(live, staged, paths);
        } finally {
            discard(staged.toFile());
        }
    }

    private static List<Path> extract(File archive, Path staged, Path live) throws IOException {
        List<Path> paths = new ArrayList<>();
        Set<String> names = new HashSet<>();
        byte[] buffer = new byte[128 * 1024];
        try (ZipFile zip = new ZipFile(archive)) {
            String prefix = zip.getEntry("files/" + VERSION) != null ? "files/" : "";
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.startsWith(prefix) || name.contains("\\") || name.contains(":")) {
                    throw new IOException("ZIP ichida noto‘g‘ri yo‘l bor.");
                }
                name = name.substring(prefix.length());
                if (name.isEmpty() && entry.isDirectory()) continue;
                Path path = Paths.get(name);
                String key = path.toString().toLowerCase(Locale.ROOT).replace('\\', '/');
                if (path.isAbsolute() || path.startsWith("..") || key.isEmpty() || !path.normalize().equals(path)
                        || key.equals("downloads") || key.startsWith("downloads/")
                        || !names.add(key) || !live.resolve(path).toFile().getCanonicalFile().toPath().startsWith(live)) {
                    throw new IOException("ZIP yo‘li xavfsiz emas yoki takrorlangan.");
                }
                Path dest = staged.resolve(path);
                // Parent directories are created for actual files only. Empty directory
                // entries alone must never make an incomplete archive look installed.
                if (entry.isDirectory()) continue;
                if (entry.getSize() < 0 || entry.getSize() > staged.toFile().getUsableSpace() - RESERVE) {
                    throw new IOException("Keshni ochish uchun joy yetarli emas.");
                }
                Files.createDirectories(dest.getParent());
                CRC32 checksum = new CRC32();
                long written = 0;
                try (InputStream in = zip.getInputStream(entry);
                     OutputStream out = Files.newOutputStream(dest)) {
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        written += n;
                        if (written > entry.getSize()) throw new IOException("ZIP hajmi mos emas.");
                        checksum.update(buffer, 0, n);
                        out.write(buffer, 0, n);
                    }
                }
                if (written != entry.getSize() || checksum.getValue() != entry.getCrc()) {
                    throw new IOException("Kesh arxivi buzilgan.");
                }
                paths.add(path);
            }
        }
        return paths;
    }

    // Only publish the marker once every file has been installed. Roll back failed moves.
    private static void commit(Path live, Path staged, List<Path> paths) throws IOException {
        Path marker = Paths.get(VERSION);
        paths.remove(marker);
        paths.add(marker);
        Path backup = Files.createTempDirectory(staged.getParent(), "previous-");
        List<Path> saved = new ArrayList<>();
        List<Path> published = new ArrayList<>();
        try {
            if (Files.exists(live.resolve(marker))) save(live, backup, marker, saved);
            for (Path path : paths) {
                Path dest = live.resolve(path);
                if (Files.exists(dest)) save(live, backup, path, saved);
                Files.createDirectories(dest.getParent());
                Files.move(staged.resolve(path), dest);
                published.add(path);
            }
        } catch (IOException failure) {
            Collections.reverse(saved);
            for (Path path : published) Files.deleteIfExists(live.resolve(path));
            for (Path path : saved) Files.move(backup.resolve(path), live.resolve(path));
            discard(backup.toFile());
            throw failure;
        }
        discard(backup.toFile());
    }

    private static void save(Path live, Path backup, Path path, List<Path> saved) throws IOException {
        Path source = live.resolve(path);
        if (!Files.isRegularFile(source)) throw new IOException("Kesh fayli o‘rnida papka bor.");
        Path dest = backup.resolve(path);
        Files.createDirectories(dest.getParent());
        Files.move(source, dest);
        saved.add(path);
    }

    private static void discard(File temp) {
        File[] children = temp.listFiles();
        if (children != null) for (File child : children) discard(child);
        temp.delete();
    }
}
