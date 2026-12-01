package mlearning.infrastructure;

import mlearning.entity.Dataset;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class IrisDatasetGatewayTest {
    @Test void loadsBundledIrisAndParsesThePinnedArffSchema() throws Exception {
        String csv;
        try (var stream = getClass().getResourceAsStream("/data/iris.csv")) {
            csv = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        Dataset bundled = new IrisDatasetGateway().load("bundled");
        Dataset parsed = IrisDatasetGateway.parse("% comment\n@RELATION iris\n@data\n" + csv, "test", true);
        assertEquals(150, bundled.size());
        assertArrayEquals(bundled.input(149), parsed.input(149));
        assertEquals(3, parsed.classes().size());
        assertThrows(IllegalArgumentException.class, () -> new IrisDatasetGateway().load("https://example.com"));
        assertThrows(IllegalArgumentException.class, () -> new IrisDatasetGateway().load(null));
    }

    @Test void rejectsWrongSchemaLabelsAndRowCount() {
        for (String csv : new String[]{"1,2,3", "1,2,3,4,unknown", "1,2,3,4,Iris-setosa", "nan,2,3,4,Iris-setosa"}) {
            assertThrows(IOException.class, () -> IrisDatasetGateway.parse(csv, "test", false));
        }
        assertThrows(IOException.class, () -> IrisDatasetGateway.parse("@RELATION iris", "test", true));
    }
}
