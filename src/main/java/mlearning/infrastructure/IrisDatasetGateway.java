package mlearning.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mlearning.entity.Dataset;
import mlearning.usecase.DatasetGateway;

/** Curated Iris adapter: bundled UCI CSV, or explicit live OpenML v1 download. */
public final class IrisDatasetGateway implements DatasetGateway {
    private static final URI METADATA = URI.create("https://www.openml.org/api/v1/json/data/61");
    private static final URI DOWNLOAD =
            URI.create("https://openml.org/data/v1/download/61/iris.arff");
    private static final List<String> FEATURES =
            List.of(
                    "Sepal length (cm)",
                    "Sepal width (cm)",
                    "Petal length (cm)",
                    "Petal width (cm)");
    private static final List<String> LABELS = List.of("setosa", "versicolor", "virginica");
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final int HTTP_OK = 200;
    private static final int MAX_RESPONSE_BYTES = 200_000;
    private static final int EXAMPLE_COUNT = 150;
    private static final int CLASS_COUNT = 50;

    private final HttpClient client =
            HttpClient.newBuilder()
                    .connectTimeout(CONNECT_TIMEOUT)
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

    @Override
    public Dataset load(String source) {
        try {
            return switch (Objects.toString(source, "")) {
                case "bundled" -> loadBundled();
                case "openml" -> loadOpenMl();
                default ->
                        throw new IllegalArgumentException(
                                "Choose bundled or openml as the dataset source.");
            };
        }
        catch (IOException exception) {
            throw new AccessException(
                    "Could not load Iris from "
                            + source
                            + ". Retry or explicitly choose the bundled dataset.",
                    exception);
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AccessException(
                    "Dataset retrieval was interrupted. Please retry.", exception);
        }
    }

    private Dataset loadBundled() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/data/iris.csv")) {
            if (stream == null) {
                throw new IOException("Bundled Iris resource is missing.");
            }
            return parse(
                    new String(stream.readAllBytes(), StandardCharsets.UTF_8),
                    "Bundled UCI Iris",
                    false);
        }
    }

    private Dataset loadOpenMl() throws IOException, InterruptedException {
        final JsonNode description =
                new ObjectMapper().readTree(fetch(METADATA)).path("data_set_description");
        if (!"61".equals(description.path("id").asText())
                || !"1".equals(description.path("version").asText())
                || !"61".equals(description.path("file_id").asText())) {
            throw new IOException("Unexpected OpenML dataset version.");
        }
        // Pinned URL, never an arbitrary URL supplied by a request or metadata response.
        return parse(fetch(DOWNLOAD), "OpenML Iris #61 - version 1 (live)", true);
    }

    private String fetch(URI uri) throws IOException, InterruptedException {
        final HttpRequest request =
                HttpRequest.newBuilder(uri)
                        .timeout(REQUEST_TIMEOUT)
                        .header("Accept", "application/json, text/plain, */*")
                        .GET()
                        .build();
        final HttpResponse<InputStream> response =
                client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != HTTP_OK) {
                throw new IOException("OpenML returned HTTP " + response.statusCode());
            }
            final byte[] bytes = body.readNBytes(MAX_RESPONSE_BYTES + 1);
            if (bytes.length > MAX_RESPONSE_BYTES) {
                throw new IOException("Dataset response is unexpectedly large.");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    /**
     * Parses only the pinned five-column Iris schema.
     *
     * @param text dataset contents
     * @param source display label of the selected source
     * @param arff whether the dataset has an ARFF header
     * @return validated Iris dataset
     * @throws IOException if the dataset contents are invalid
     */
    static Dataset parse(String text, String source, boolean arff) throws IOException {
        final List<double[]> rows = new ArrayList<>();
        final List<Integer> targets = new ArrayList<>();
        boolean data = !arff;
        try {
            for (String raw : text.split("\\R")) {
                final String line = raw.trim();
                if ("@data".equalsIgnoreCase(line)) {
                    data = true;
                }
                else if (data && !line.isEmpty() && !line.startsWith("%")) {
                    final String[] fields = line.split(",", -1);
                    if (fields.length != FEATURES.size() + 1) {
                        throw new IllegalArgumentException("Expected five Iris columns.");
                    }
                    rows.add(measurements(fields));
                    targets.add(targetIndex(fields[FEATURES.size()]));
                }
            }
            validateCounts(targets);
            return new Dataset(
                    "Iris",
                    source,
                    FEATURES,
                    LABELS,
                    rows.toArray(double[][]::new),
                    targets.stream().mapToInt(Integer::intValue).toArray());
        }
        catch (IllegalArgumentException exception) {
            throw new IOException("Invalid Iris dataset: " + exception.getMessage(), exception);
        }
    }

    private static double[] measurements(String[] fields) {
        final double[] values = new double[FEATURES.size()];
        for (int index = 0; index < values.length; index++) {
            values[index] = Double.parseDouble(fields[index].trim());
        }
        return values;
    }

    private static int targetIndex(String field) {
        final String label =
                field.trim()
                        .replace("'", "")
                        .replace("\"", "")
                        .toLowerCase(Locale.ROOT)
                        .replace("iris-", "");
        final int target = LABELS.indexOf(label);
        if (target < 0) {
            throw new IllegalArgumentException("Unknown Iris class.");
        }
        return target;
    }

    private static void validateCounts(List<Integer> targets) {
        if (targets.size() != EXAMPLE_COUNT) {
            throw new IllegalArgumentException("Expected 150 Iris examples.");
        }
        for (int label = 0; label < LABELS.size(); label++) {
            final int current = label;
            if (targets.stream().filter(value -> value == current).count() != CLASS_COUNT) {
                throw new IllegalArgumentException("Expected 50 examples of each Iris class.");
            }
        }
    }
}
