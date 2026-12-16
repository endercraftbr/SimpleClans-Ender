package net.sacredlabyrinth.phaed.simpleclans.state;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

class NoLegacyStateSyncTest {

    private static final List<Pattern> FORBIDDEN = Arrays.asList(
            Pattern.compile("\\bObjectUtils\\b"),
            Pattern.compile("\\bCLAN_CHANGED\\b"),
            Pattern.compile("\\bCLAN_DELETED\\b"),
            Pattern.compile("\\bCLANPLAYER_CHANGED\\b"),
            Pattern.compile("\\bCLANPLAYER_DELETED\\b"),
            Pattern.compile("\\breloadClan\\s*\\("),
            Pattern.compile("\\breloadClanPlayer\\s*\\("),
            Pattern.compile("\\bmodifiedClans\\b"),
            Pattern.compile("\\bmodifiedClanPlayers\\b"),
            Pattern.compile("\\bsaveModified\\s*\\("),
            Pattern.compile("\\bsendUpdate\\s*\\("),
            Pattern.compile("\\bsendDelete\\s*\\("),
            Pattern.compile("\\bmembership_version\\b"),
            Pattern.compile("\\bmembershipVersion\\b"),
            Pattern.compile("\\bgetMembershipVersion\\s*\\("),
            Pattern.compile("\\bsetMembershipVersion\\s*\\(")
    );

    private static final List<String> ALLOWED_PATH_FRAGMENTS = Arrays.asList(
            "NoLegacyStateSyncTest.java",
            "ClanStateSchema.java",
            "ClanStateSchemaTest.java"
    );

    @Test
    void productionSourcesDoNotReferenceLegacyStateSync() throws Exception {
        Path root = Paths.get("src").toAbsolutePath();
        List<String> violations = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                String name = file.toString().replace('\\', '/');
                if (!name.endsWith(".java") && !name.endsWith(".properties")) {
                    return FileVisitResult.CONTINUE;
                }
                if (ALLOWED_PATH_FRAGMENTS.stream().anyMatch(name::contains)) {
                    return FileVisitResult.CONTINUE;
                }
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int index = 0; index < lines.size(); index++) {
                    String line = lines.get(index);
                    for (Pattern pattern : FORBIDDEN) {
                        if (pattern.matcher(line).find()) {
                            violations.add(name + ":" + (index + 1) + ": " + line.trim());
                        }
                    }
                }
                return FileVisitResult.CONTINUE;
            }
        });
        assertTrue(violations.isEmpty(), "Legacy state sync symbols found:\n" + String.join("\n", violations));
    }
}
