package mlearning;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

/** Guards the lecture's dependency rule directly from each Java import declaration. */
class ArchitectureTest {
    @Test void desktopHasNoWebServerOrAlternativeGuiFramework() throws Exception {
        try (var files = Files.walk(Path.of("src/main"))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.toString();
                assertFalse(name.endsWith(".html") || name.endsWith(".css") || name.endsWith(".js"), name);
                if (name.endsWith(".java")) {
                    String source = Files.readString(file);
                    assertFalse(source.contains("import com.sun.net.httpserver"), name);
                    assertFalse(source.contains("import javafx"), name);
                }
            }
        }
    }

    @Test void innerLayersNeverImportOuterLayersOrDeliveryFrameworks() throws Exception {
        Path root = Path.of("src/main/java/mlearning");
        Pattern forbidden = Pattern.compile("import (mlearning\\.(adapter|infrastructure|app|desktop)|com\\.fasterxml|com\\.sun|javax\\.swing|java\\.(net|io|awt))");
        for (String layer : new String[]{"entity", "usecase"}) {
            try (var files = Files.walk(root.resolve(layer))) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    String source = Files.readString(file);
                    assertFalse(forbidden.matcher(source).find(), "Outward dependency in " + file);
                    if (layer.equals("entity")) assertFalse(source.contains("import mlearning.usecase"), file.toString());
                }
            }
        }
        try (var files = Files.walk(root.resolve("adapter"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                assertFalse(source.contains("import mlearning.infrastructure"), file.toString());
                assertFalse(source.contains("import mlearning.app"), file.toString());
                assertFalse(source.contains("import mlearning.desktop"), file.toString());
                assertFalse(source.contains("import javax.swing"), file.toString());
                assertFalse(source.contains("import java.awt"), file.toString());
            }
        }
    }
}
