package dev.wakey;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Every PostgreSQL-only place in the server sources must be listed in ADR 0008. */
@Tag("guard")
class PostgresOnlyRegistryTest {

    private static final String MARKER = "postgres-only";

    private static final String REGISTRY = "docs/decisions/0008-postgresql-only.md";

    private static final String MAIN_SOURCES = "server/src/main";

    private static final Pattern ROW_FILE = Pattern.compile("`(server/src/main/[^`]+)`");

    @Test
    void everyPostgresOnlyMarkerHasARowInTheRegistry() throws IOException {
        // given
        Path repositoryRoot = repositoryRoot();
        String registry = Files.readString(repositoryRoot.resolve(REGISTRY));
        List<String> markedFiles = markedFiles(repositoryRoot);

        // when
        List<String> missingRows =
                markedFiles.stream().filter(file -> !registry.contains(file)).toList();

        // then
        assertThat(missingRows)
                .as("files with a postgres-only marker must have a row in ADR 0008")
                .isEmpty();
    }

    @Test
    void everyRegistryRowPointsAtAMarkedFile() throws IOException {
        // given
        Path repositoryRoot = repositoryRoot();
        String registry = Files.readString(repositoryRoot.resolve(REGISTRY));
        List<String> listedFiles = listedFiles(registry);

        // when
        List<String> staleRows = listedFiles.stream()
                .filter(file -> !isMarked(repositoryRoot.resolve(file)))
                .toList();

        // then
        assertThat(listedFiles).as("the registry lists PostgreSQL-only files").isNotEmpty();
        assertThat(staleRows)
                .as("ADR 0008 rows must point at existing files that still carry the postgres-only marker")
                .isEmpty();
    }

    @Test
    void everyMarkerHasItsOwnRegistryRow() throws IOException {
        // given
        Path repositoryRoot = repositoryRoot();
        String registry = Files.readString(repositoryRoot.resolve(REGISTRY));

        // when
        Map<String, Long> rowsPerFile = rowsPerFile(registry);
        Map<String, Long> markersPerFile = markersPerFile(repositoryRoot);

        // then
        assertThat(rowsPerFile)
                .as("each postgres-only marker needs its own row in ADR 0008")
                .isEqualTo(markersPerFile);
    }

    private static Map<String, Long> rowsPerFile(String registry) {
        Map<String, Long> rows = new TreeMap<>();
        Matcher matcher = ROW_FILE.matcher(registry);
        while (matcher.find()) {
            rows.merge(matcher.group(1), 1L, Long::sum);
        }
        return rows;
    }

    private static Map<String, Long> markersPerFile(Path repositoryRoot) throws IOException {
        Path sources = repositoryRoot.resolve(MAIN_SOURCES);
        Map<String, Long> markers = new TreeMap<>();
        try (Stream<Path> paths = Files.walk(sources)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                long count = markerCount(path);
                if (count > 0) {
                    markers.put(toRepositoryPath(repositoryRoot, path), count);
                }
            }
        }
        return markers;
    }

    private static long markerCount(Path path) {
        try {
            String content = Files.readString(path);
            return content.split(MARKER, -1).length - 1L;
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read " + path, exception);
        }
    }

    private static List<String> listedFiles(String registry) {
        return ROW_FILE.matcher(registry)
                .results()
                .map(match -> match.group(1))
                .distinct()
                .toList();
    }

    private static boolean isMarked(Path path) {
        return Files.isRegularFile(path) && containsMarker(path);
    }

    private static List<String> markedFiles(Path repositoryRoot) throws IOException {
        Path sources = repositoryRoot.resolve(MAIN_SOURCES);
        try (Stream<Path> paths = Files.walk(sources)) {
            return paths.filter(Files::isRegularFile)
                    .filter(PostgresOnlyRegistryTest::containsMarker)
                    .map(path -> toRepositoryPath(repositoryRoot, path))
                    .sorted()
                    .toList();
        }
    }

    private static boolean containsMarker(Path path) {
        String fileName = path.getFileName().toString();
        if (fileName.contains(MARKER)) {
            return true;
        }
        try {
            String content = Files.readString(path);
            return content.contains(MARKER);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read " + path, exception);
        }
    }

    private static String toRepositoryPath(Path repositoryRoot, Path path) {
        String relative = repositoryRoot.relativize(path).toString();
        return relative.replace('\\', '/');
    }

    private static Path repositoryRoot() {
        Path current = Path.of("").toAbsolutePath();
        Path marker = current.resolve(REGISTRY);
        if (Files.exists(marker)) {
            return current;
        }
        Path parent = current.getParent();
        if (parent != null && Files.exists(parent.resolve(REGISTRY))) {
            return parent;
        }
        throw new IllegalStateException("Cannot find " + REGISTRY + " from " + current);
    }
}
