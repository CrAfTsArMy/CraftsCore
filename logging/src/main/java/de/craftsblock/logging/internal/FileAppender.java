package de.craftsblock.logging.internal;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class FileAppender implements AutoCloseable {

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[;\\d]*m");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final Path directory;
    private final int maxFiles;

    private BufferedWriter writer;

    public FileAppender(Path directory, int maxFiles) throws IOException {
        if (maxFiles < 0) {
            throw new IllegalArgumentException("maxFiles cannot be negative");
        }

        this.directory = directory;
        this.maxFiles = maxFiles;

        open();
    }

    private void open() throws IOException {
        Files.createDirectories(directory);
        rotateOldFiles();

        Path latest = directory.resolve("latest.log");
        if (Files.exists(latest) && Files.size(latest) > 0) {
            BasicFileAttributes attrs = Files.readAttributes(
                    latest,
                    BasicFileAttributes.class
            );

            String date = attrs.creationTime()
                    .toInstant()
                    .atZone(ZoneId.systemDefault())
                    .format(DATE);

            Path target;
            int index = 1;

            do {
                target = directory.resolve(date + "_" + index++ + ".log");
            } while (Files.exists(target));

            try {
                Files.move(latest, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(latest, target);
            }

            rotateOldFiles();
        }

        writer = Files.newBufferedWriter(
                latest,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }

    private void rotateOldFiles() throws IOException {
        if (maxFiles == 0 || Files.notExists(directory)) {
            return;
        }

        try (Stream<Path> paths = Files.list(directory)) {
            List<Path> old = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> !p.getFileName()
                            .toString()
                            .equals("latest.log"))
                    .sorted(Comparator.comparingLong(
                            FileAppender::modified
                    ))
                    .toList();

            int remove = Math.max(0, old.size() - maxFiles + 1);
            for (int i = 0; i < remove; i++) {
                Files.deleteIfExists(old.get(i));
            }
        }
    }

    private static long modified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException ignored) {
            return Long.MIN_VALUE;
        }
    }

    public void append(String line) throws IOException {
        if (writer == null) {
            return;
        }

        writer.write(ANSI.matcher(line).replaceAll(""));
        writer.newLine();
    }

    public void flush() throws IOException {
        if (writer != null) {
            writer.flush();
        }
    }

    @Override
    public void close() throws IOException {
        if (writer != null) {
            writer.flush();
            writer.close();

            writer = null;
        }
    }

    @Override
    public int hashCode() {
        return Objects.hash(directory);
    }

}
