package mlearning;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/** Guards the lecture's dependency rule directly from each Java import declaration. */
class ArchitectureTest {
    @Test
    void desktopHasNoWebServerOrAlternativeGuiFramework() throws Exception {
        try (var files = Files.walk(Path.of("src/main"))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                final String name = file.toString();
                assertFalse(
                        name.endsWith(".html") || name.endsWith(".css") || name.endsWith(".js"),
                        name);
                if (name.endsWith(".java")) {
                    final String source = Files.readString(file);
                    assertFalse(source.contains("import com.sun.net.httpserver"), name);
                    assertFalse(source.contains("import javafx"), name);
                }
            }
        }
    }

    @Test
    void innerLayersNeverImportOuterLayersOrDeliveryFrameworks() throws Exception {
        final Path root = Path.of("src/main/java/mlearning");
        final Pattern forbidden =
                Pattern.compile(
                        "import (mlearning\\.(interface_adapter|data_access|app|views)"
                                + "|com\\.fasterxml|com\\.sun|javax\\.swing|java\\.(net|io|awt))");
        for (String layer : new String[] {"entities", "use_case"}) {
            try (var files = Files.walk(root.resolve(layer))) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    final String source = Files.readString(file);
                    assertFalse(forbidden.matcher(source).find(), "Outward dependency in " + file);
                    if ("entities".equals(layer)) {
                        assertFalse(source.contains("import mlearning.use_case"), file.toString());
                    }
                }
            }
        }
        try (var files = Files.walk(root.resolve("interface_adapter"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                final String source = Files.readString(file);
                assertFalse(source.contains("import mlearning.data_access"), file.toString());
                assertFalse(source.contains("import mlearning.app"), file.toString());
                assertFalse(source.contains("import mlearning.views"), file.toString());
                assertFalse(source.contains("import javax.swing"), file.toString());
                assertFalse(source.contains("import java.awt"), file.toString());
            }
        }
    }
}
