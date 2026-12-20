package com.makerverse.platform.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Source-level guard for the modular-monolith and pure-studio boundaries in WP01. */
class ModuleBoundaryTest {
    private static final Pattern PACKAGE = Pattern.compile("^\\s*package\\s+([\\w.]+)\\s*;");
    private static final Pattern IMPORT = Pattern.compile("^\\s*import\\s+(?:static\\s+)?([\\w.]+)(?:\\.\\*)?\\s*;");
    private static final List<String> STUDIO_ROOTS = List.of(
            "com.makerverse.paper", "com.makerverse.book", "com.makerverse.brick");
    private static final List<String> INFRASTRUCTURE_IMPORTS = List.of(
            "org.springframework.", "java.sql.", "javax.sql.", "jakarta.servlet.",
            "com.fasterxml.jackson.", "tools.jackson.");

    @Test
    void productionPackagesStayWithinDeclaredModularMonolithRoots() throws IOException {
        Path sourceRoot = Path.of("src/main/java");
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(sourceRoot)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                inspect(file, Files.readAllLines(file), violations);
            }
        }
        assertTrue(violations.isEmpty(), () -> "Module boundary violations:\n" + String.join("\n", violations));
    }

    @Test
    void studioRulesRejectCrossStudioAndInfrastructureImports() {
        List<String> violations = new ArrayList<>();
        inspect(Path.of("PaperExample.java"), List.of(
                "package com.makerverse.paper.geometry;",
                "import com.makerverse.book.imposition.BookLayout;",
                "import org.springframework.jdbc.core.JdbcTemplate;"), violations);
        assertTrue(violations.stream().anyMatch(value -> value.contains("cross-studio")));
        assertTrue(violations.stream().anyMatch(value -> value.contains("infrastructure")));
    }

    private static void inspect(Path file, List<String> lines, List<String> violations) {
        String packageName = lines.stream().map(PACKAGE::matcher).filter(Matcher::find)
                .map(matcher -> matcher.group(1)).findFirst().orElse("");
        if (!declaredRoot(packageName)) {
            violations.add(file + ": package is outside declared application roots: " + packageName);
            return;
        }
        String studio = STUDIO_ROOTS.stream().filter(root -> packageName.equals(root) || packageName.startsWith(root + "."))
                .findFirst().orElse(null);
        if (studio == null) return;
        for (String line : lines) {
            Matcher matcher = IMPORT.matcher(line);
            if (!matcher.find()) continue;
            String imported = matcher.group(1);
            if (STUDIO_ROOTS.stream().filter(root -> !root.equals(studio))
                    .anyMatch(root -> imported.equals(root) || imported.startsWith(root + "."))) {
                violations.add(file + ": cross-studio dependency " + imported);
            }
            if (INFRASTRUCTURE_IMPORTS.stream().anyMatch(imported::startsWith)) {
                violations.add(file + ": infrastructure dependency in pure studio package " + imported);
            }
        }
    }

    private static boolean declaredRoot(String packageName) {
        if (packageName.equals("com.makerverse")) return true;
        return List.of("com.makerverse.identity", "com.makerverse.platform", "com.makerverse.paper",
                        "com.makerverse.book", "com.makerverse.brick")
                .stream().anyMatch(root -> packageName.equals(root) || packageName.startsWith(root + "."));
    }
}
