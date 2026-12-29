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

final public class AppConfig {
    private static final int COMMIT_MESSAGE_HISTORY_LIMIT = 20;
    private static final Path HOME_DIRECTORY = Path.of(System.getProperty("user.home"));
    private final Path configFile;
    private Map<String, Object> settings = new LinkedHashMap<>();

    AppConfig() {
        this(configFilePath());
    }

    public AppConfig(Path configFile) {
        this.configFile = configFile == null ? null : configFile.toAbsolutePath().normalize();
    }

    static Settings loadSettings() {
        return new AppConfig().load();
    }

    Settings load() {
        if (configFile == null || !Files.isRegularFile(configFile)) {
            settings = new LinkedHashMap<>();
            return Settings.defaults();
        }

        try {
            try (var reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                settings = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
            }
            if (settings == null) {
                settings = new LinkedHashMap<>();
            } else {
                Path directory = HOME_DIRECTORY;
                if (settings.get("currentDirectory") instanceof String configuredDirectory
                        && !configuredDirectory.isBlank()) {
                    Path candidate = Path.of(configuredDirectory);
                    if (Files.isDirectory(candidate)) {
                        directory = candidate;
                    }
                }
                List<Double> statusColumnWidths = numberList(settings.get("statusColumnWidths"));
                return new Settings(directory, statusColumnWidths);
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

    static void saveSettings(Path directory,
                             List<Double> statusColumnWidths) throws IOException {
        new AppConfig().save(directory, statusColumnWidths);
    }

    public void setWindowRectangle(String windowName, double x, double y, double width, double height) {
        List<Double> r = new ArrayList<>();
        r.add(x);
        r.add(y);
        r.add(width);
        r.add(height);
        settings.put(windowName + ".rectangle", r);
    }

    public List<String> getCommitMessageHistory() {
        Object value = settings.get("commitMessageHistory");
        if (!(value instanceof List<?> messages)) return List.of();
        ArrayList<String> history = new ArrayList<>();
        for (Object message : messages) {
            if (message instanceof String text && !text.isBlank() && !history.contains(text)) {
                history.add(text);
                if (history.size() == COMMIT_MESSAGE_HISTORY_LIMIT) break;
            }
        }
        return List.copyOf(history);
    }

    public void addCommitMessageHistory(String message) {
        if (message == null || message.isBlank()) return;
        ArrayList<String> history = new ArrayList<>(getCommitMessageHistory());
        history.remove(message);
        history.add(0, message);
        if (history.size() > COMMIT_MESSAGE_HISTORY_LIMIT) {
            history.subList(COMMIT_MESSAGE_HISTORY_LIMIT, history.size()).clear();
        }
        settings.put("commitMessageHistory", history);
    }

    public WindowRectangle getWindowRectangle(String windowName) {
        Object value = settings.get(windowName + ".rectangle");
        if (!(value instanceof List<?> rectangle) || rectangle.size() != 4
                || rectangle.stream().anyMatch(item -> !(item instanceof Number))) {
            return null;
        }
        return new WindowRectangle(
                ((Number) rectangle.get(0)).doubleValue(),
                ((Number) rectangle.get(1)).doubleValue(),
                ((Number) rectangle.get(2)).doubleValue(),
                ((Number) rectangle.get(3)).doubleValue());
    }

    public List<Path> getRegisteredDirectories() {
        List<Path> directories = new ArrayList<>();
        Object value = settings.get("registeredDirectories");
        if (value instanceof List<?> configuredDirectories) {
            for (Object item : configuredDirectories) {
                if (item instanceof String directory && !directory.isBlank()) {
                    try {
                        Path path = Path.of(directory).toAbsolutePath().normalize();
                        if (Files.isDirectory(path) && !directories.contains(path)) directories.add(path);
                    } catch (RuntimeException ignored) {
                        // Ignore invalid saved paths.
                    }
                }
            }
        }
        return List.copyOf(directories);
    }

    public void setRegisteredDirectories(List<Path> directories) {
        settings.put("registeredDirectories", directories.stream()
                .map(path -> path.toAbsolutePath().normalize().toString()).toList());
    }

    public Preferences getPreferences() {
        Double fontSize = number(settings.get("fontSize"));
        Map<String, String> toolPaths = new LinkedHashMap<>();
        for (String tool : List.of("git", "gitk", "winmerge", "meld", "p4merge")) {
            Object configuredPath = settings.get(tool + "Path");
            toolPaths.put(tool, configuredPath instanceof String path ? path : "");
        }
        Object diffTool = settings.get("diffTool");
        Object mergeTool = settings.get("mergeTool");
        return new Preferences(fontSize, toolPaths,
                diffTool instanceof String value ? value : "",
                mergeTool instanceof String value ? value : "",
                Boolean.TRUE.equals(settings.get("removeMergeMessageComments")));
    }

    public void setPreferences(Preferences preferences) {
        if (preferences == null) throw new IllegalArgumentException("preferences must not be null");
        if (preferences.fontSize() == null) settings.remove("fontSize");
        else settings.put("fontSize", preferences.fontSize());
        preferences.toolPaths().forEach((tool, path) -> settings.put(tool + "Path", path));
        settings.put("diffTool", preferences.diffTool());
        settings.put("mergeTool", preferences.mergeTool());
        settings.put("removeMergeMessageComments", preferences.removeMergeMessageComments());
    }

    public record Preferences(Double fontSize, Map<String, String> toolPaths,
                              String diffTool, String mergeTool,
                              boolean removeMergeMessageComments) {
        public Preferences {
            toolPaths = Map.copyOf(toolPaths);
        }
    }

    void save(Path directory,
              List<Double> statusColumnWidths) throws IOException {
        if (configFile == null) {
            throw new IOException("No configuration file was configured");
        }
        Files.createDirectories(configFile.getParent());
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setPrettyFlow(true);
        Yaml yaml = new Yaml(options);
        settings.put("currentDirectory", directory.toString());
        /*
        settings.put("windowX", x);
        settings.put("windowY", y);
        settings.put("windowWidth", width);
        settings.put("windowHeight", height);
         */
        settings.put("statusColumnWidths", statusColumnWidths);
        try (var writer = Files.newBufferedWriter(configFile, StandardCharsets.UTF_8)) {
            yaml.dump(settings, writer);
        }
    }

    record Settings(Path currentDirectory,
                    List<Double> statusColumnWidths) {
        static Settings defaults() {
            return new Settings(HOME_DIRECTORY, List.of());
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
