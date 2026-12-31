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
import java.util.concurrent.TimeUnit;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

final public class AppConfig {
    private static final int COMMIT_MESSAGE_HISTORY_LIMIT = 20;
    static final List<String> PROGRAM_NAMES = List.of("git", "gitk", "WinMergeU", "meld", "p4merge");
    static final List<String> DIFF_MERGE_PROGRAM_NAMES = List.of("winmerge", "meld", "p4merge");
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
        } else {
            try {
                Object loaded;
                try (var reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                    loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
                }
                settings = new LinkedHashMap<>();
                if (loaded instanceof Map<?, ?> values) {
                    values.forEach((key, value) -> {
                        if (key instanceof String name) settings.put(name, value);
                    });
                }
            } catch (IOException | RuntimeException ignored) {
                // Use defaults when the configuration is unreadable or invalid.
                settings = new LinkedHashMap<>();
            }
        }
        resolveProgramPaths();

        Path directory = HOME_DIRECTORY;
        if (settings.get("currentDirectory") instanceof String configuredDirectory
                && !configuredDirectory.isBlank()) {
            try {
                Path candidate = Path.of(configuredDirectory);
                if (Files.isDirectory(candidate)) directory = candidate;
            } catch (RuntimeException ignored) {
                // Keep the home directory for an invalid configured path.
            }
        }
        return new Settings(directory, numberList(settings.get("statusColumnWidths")));
    }

    private void resolveProgramPaths() {
        Map<String, Object> programs = new LinkedHashMap<>();
        Object configuredPrograms = settings.get("programs");
        if (configuredPrograms instanceof Map<?, ?> values) {
            values.forEach((key, value) -> {
                if (key instanceof String name) programs.put(name, value);
            });
        }
        for (String program : PROGRAM_NAMES) {
            Object value = programs.get(program);
            if (!(value instanceof String)) {
                programs.put(program, findProgram(program));
            }
        }
        settings.put("programs", programs);
    }

    private static String findProgram(String program) {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        boolean windows = osName.contains("win");
        String lookupCommand = windows ? "where.exe" : "which";
        Process process = null;
        String output = "";
        try {
            process = new ProcessBuilder(lookupCommand, program).redirectErrorStream(true).start();
            if (process.waitFor(3, TimeUnit.SECONDS)) {
                if (process.exitValue() == 0) {
                    output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                }
            } else {
                process.destroyForcibly();
            }
        } catch (IOException ignored) {
            // Fall back to known Windows install locations when where.exe is unavailable.
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
        return resolveProgramPath(output, program, windows, System.getenv());
    }

    static String resolveProgramPath(String lookupOutput, String program, boolean windows,
                                     Map<String, String> environment) {
        String pathFromLookup = firstValidPath(lookupOutput, windows);
        if (!pathFromLookup.isEmpty()) return pathFromLookup;
        return windows ? firstExistingProgramCandidate(windowsProgramCandidates(program, environment)) : "";
    }

    static String firstValidPath(String output, boolean windows) {
        if (output == null || output.isBlank()) return "";
        for (String line : output.split("\\R")) {
            if (line.isBlank()) continue;
            try {
                Path candidate = Path.of(line.trim()).toAbsolutePath().normalize();
                if (Files.isRegularFile(candidate) && (windows || Files.isExecutable(candidate))) {
                    return candidate.toString();
                }
            } catch (RuntimeException ignored) {
                // Ignore non-path output and consider the next result.
            }
        }
        return "";
    }

    static List<Path> windowsProgramCandidates(String program, Map<String, String> environment) {
        String executable;
        String directory;
        switch (program) {
            case "git" -> {
                directory = "Git";
                executable = "git.exe";
            }
            case "gitk" -> {
                directory = "Git";
                executable = "gitk.exe";
            }
            case "WinMergeU" -> {
                directory = "WinMerge";
                executable = "WinMergeU.exe";
            }
            case "meld" -> {
                directory = "Meld";
                executable = "Meld.exe";
            }
            case "p4merge" -> {
                directory = "Perforce";
                executable = "p4merge.exe";
            }
            default -> {
                return List.of();
            }
        }

        List<Path> candidates = new ArrayList<>();
        Path installRelativePath = "git".equals(program) || "gitk".equals(program)
                ? Path.of(directory, "cmd", executable) : Path.of(directory, executable);
        String programFiles = getEnvironmentIgnoreCase(environment, "ProgramFiles");
        addProgramFilesCandidate(candidates, programFiles, installRelativePath);
        addProgramFilesCandidate(candidates, getEnvironmentIgnoreCase(environment, "ProgramFiles(x86)"), installRelativePath);
        if (programFiles != null && !programFiles.isBlank()) {
            addProgramFilesCandidate(candidates, programFiles + " (x86)", installRelativePath);
        }
        if ("git".equals(program) || "gitk".equals(program)) {
            candidates = appendCandidate(candidates, getEnvironmentIgnoreCase(environment, "LOCALAPPDATA"),
                    Path.of("Programs", "Git", "cmd", executable));
        } else if ("WinMergeU".equals(program)) {
            candidates = appendCandidate(candidates, getEnvironmentIgnoreCase(environment, "LOCALAPPDATA"),
                    Path.of("Programs", "WinMerge", executable));
        } else if ("meld".equals(program)) {
            candidates = appendCandidate(candidates, getEnvironmentIgnoreCase(environment, "LOCALAPPDATA"),
                    Path.of("Programs", "Meld", executable));
        } else if ("p4merge".equals(program)) {
            candidates = appendCandidate(candidates, getEnvironmentIgnoreCase(environment, "SystemDrive"),
                    Path.of("Perforce", executable));
        }
        return List.copyOf(candidates);
    }

    private static String getEnvironmentIgnoreCase(Map<String, String> environment, String name) {
        return environment.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .map(Map.Entry::getValue)
                .findFirst().orElse(null);
    }

    private static void addProgramFilesCandidate(List<Path> candidates, String root, Path relativePath) {
        appendCandidate(candidates, root, relativePath);
    }

    private static List<Path> appendCandidate(List<Path> candidates, String root, Path relativePath) {
        if (root == null || root.isBlank()) return candidates;
        try {
            Path candidate = Path.of(root).resolve(relativePath).toAbsolutePath().normalize();
            if (!candidates.contains(candidate)) candidates.add(candidate);
        } catch (RuntimeException ignored) {
            // Ignore malformed environment paths.
        }
        return candidates;
    }

    static String firstExistingProgramCandidate(List<Path> candidates) {
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) return candidate.toString();
        }
        return "";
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
        Object configuredPrograms = settings.get("programs");
        Map<?, ?> programs = configuredPrograms instanceof Map<?, ?> values ? values : Map.of();
        for (String tool : PROGRAM_NAMES) {
            Object configuredPath = programs.get(tool);
            toolPaths.put(tool, configuredPath instanceof String path ? path : "");
        }
        Object diffTool = settings.get("diffTool");
        Object mergeTool = settings.get("mergeTool");
        Object removeMergeMessageComments = settings.get("removeMergeMessageComments");
        return new Preferences(fontSize, toolPaths,
                diffTool instanceof String value ? normalizeDiffTool(value) : "",
                mergeTool instanceof String value ? value : "",
                removeMergeMessageComments instanceof Boolean value ? value : true);
    }

    public void setPreferences(Preferences preferences) {
        if (preferences == null) throw new IllegalArgumentException("preferences must not be null");
        if (preferences.fontSize() == null) settings.remove("fontSize");
        else settings.put("fontSize", preferences.fontSize());
        Map<String, Object> programs = new LinkedHashMap<>();
        Object configuredPrograms = settings.get("programs");
        if (configuredPrograms instanceof Map<?, ?> values) {
            values.forEach((key, value) -> {
                if (key instanceof String name) programs.put(name, value);
            });
        }
        for (String tool : PROGRAM_NAMES) {
            programs.put(tool, preferences.toolPaths().getOrDefault(tool, ""));
        }
        settings.put("programs", programs);
        settings.put("diffTool", normalizeDiffTool(preferences.diffTool()));
        settings.put("mergeTool", preferences.mergeTool());
        settings.put("removeMergeMessageComments", preferences.removeMergeMessageComments());
    }

    public String getProgramPath(String program) {
        Object configuredPrograms = settings.get("programs");
        if (!(configuredPrograms instanceof Map<?, ?> programs)) return "";
        Object path = programs.get(program);
        return path instanceof String value ? value : "";
    }

    static String programPathKeyForDiffTool(String diffTool) {
        return "winmerge".equals(diffTool) ? "WinMergeU" : diffTool;
    }

    private static String normalizeDiffTool(String diffTool) {
        return DIFF_MERGE_PROGRAM_NAMES.contains(diffTool) ? diffTool : "";
    }

    public void setProgramPath(String program, String path) {
        Map<String, Object> programs = new LinkedHashMap<>();
        Object configuredPrograms = settings.get("programs");
        if (configuredPrograms instanceof Map<?, ?> values) {
            values.forEach((key, value) -> {
                if (key instanceof String name) programs.put(name, value);
            });
        }
        programs.put(program, path == null ? "" : path);
        settings.put("programs", programs);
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
