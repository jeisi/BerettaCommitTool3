package com.slmails.jeisi;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Locale;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

final class AppConfig {
    private static final Path HOME_DIRECTORY = Path.of(System.getProperty("user.home"));
    private final Path configFile;

    AppConfig() {
        this(configFilePath());
    }

    AppConfig(Path configFile) {
        this.configFile = configFile.toAbsolutePath().normalize();
    }

    static Settings loadSettings() {
        return new AppConfig().load();
    }

    Settings load() {
        if (!Files.isRegularFile(configFile)) {
            return Settings.defaults();
        }

        try {
            Object data;
            try (var reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                data = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
            }
            if (data instanceof Map<?, ?> settings) {
                Path directory = HOME_DIRECTORY;
                if (settings.get("currentDirectory") instanceof String configuredDirectory
                        && !configuredDirectory.isBlank()) {
                    Path candidate = Path.of(configuredDirectory);
                    if (Files.isDirectory(candidate)) {
                        directory = candidate;
                    }
                }
                Double x = number(settings.get("windowX"));
                Double y = number(settings.get("windowY"));
                Double width = number(settings.get("windowWidth"));
                Double height = number(settings.get("windowHeight"));
                List<Double> statusColumnWidths = numberList(settings.get("statusColumnWidths"));
                return new Settings(directory, x, y, width, height, statusColumnWidths);
            }
        } catch (IOException | RuntimeException ignored) {
            // Use the home directory when the configuration is unreadable or invalid.
        }
        return Settings.defaults();
    }

    private static Double number(Object value) {
        return value instanceof Number number ? number.doubleValue() : null;
    }

    private static List<Double> numberList(Object value) {
        if (!(value instanceof List<?> values)) {
            return List.of();
        }
        List<Double> result = new ArrayList<>(values.size());
        for (Object item : values) {
            Double number = number(item);
            if (number == null) {
                return List.of();
            }
            result.add(number);
        }
        return List.copyOf(result);
    }

    static void saveSettings(Path directory, double x, double y, double width, double height,
                             List<Double> statusColumnWidths) throws IOException {
        new AppConfig().save(directory, x, y, width, height, statusColumnWidths);
    }

    void save(Path directory, double x, double y, double width, double height,
              List<Double> statusColumnWidths) throws IOException {
        Files.createDirectories(configFile.getParent());
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setPrettyFlow(true);
        Yaml yaml = new Yaml(options);
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("currentDirectory", directory.toString());
        settings.put("windowX", x);
        settings.put("windowY", y);
        settings.put("windowWidth", width);
        settings.put("windowHeight", height);
        settings.put("statusColumnWidths", statusColumnWidths);
        try (var writer = Files.newBufferedWriter(configFile, StandardCharsets.UTF_8)) {
            yaml.dump(settings, writer);
        }
    }

    record Settings(Path currentDirectory, Double windowX, Double windowY, Double windowWidth, Double windowHeight,
                    List<Double> statusColumnWidths) {
        static Settings defaults() {
            return new Settings(HOME_DIRECTORY, null, null, null, null, List.of());
        }

        boolean hasWindowBounds() {
            return windowX != null && windowY != null && windowWidth != null && windowHeight != null;
        }
    }

    static Path configFilePath() {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (osName.contains("win")) {
            return HOME_DIRECTORY.resolve("AppData").resolve("BerettaCommitTool3").resolve("config.txt");
        }
        return HOME_DIRECTORY.resolve(".config").resolve("BerettaCommitTool3").resolve("config.txt");
    }
}
