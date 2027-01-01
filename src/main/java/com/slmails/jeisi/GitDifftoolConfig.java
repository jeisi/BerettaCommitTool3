package com.slmails.jeisi;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class GitDifftoolConfig {
    private GitDifftoolConfig() {}

    static void synchronize(AppConfig config) throws IOException {
        synchronize(config, Map.of());
    }

    static void synchronize(AppConfig config, Map<String, String> environment) throws IOException {
        String tool = config.getPreferences().diffTool();
        if (!AppConfig.DIFF_MERGE_PROGRAM_NAMES.contains(tool)) return;
        String path = config.getProgramPath(AppConfig.programPathKeyForDiffTool(tool));
        String git = config.getProgramPath("git");
        if (path.isBlank() || git.isBlank()) return;

        String normalizedPath = path.replace('\\', '/');
        ensureValue(git, "difftool." + tool + ".path", normalizedPath, environment);
        if ("winmerge".equals(tool)) {
            // Git evaluates custom difftool commands with its shell.
            String executable = "'" + normalizedPath.replace("'", "'\\''") + "'";
            String command = executable + " -e -ub -dl \"Base - $LOCAL\""
                    + " -dr \"Mine - $REMOTE\" \"$LOCAL\" \"$REMOTE\"";
            ensureValue(git, "difftool.winmerge.cmd", command, environment);
        }
    }

    private static void ensureValue(String git, String key, String value, Map<String, String> environment) throws IOException {
        Result existing = run(git, List.of("config", "--global", "--null", "--get-all", key), environment);
        if (existing.exitCode() != 0 && existing.exitCode() != 1) {
            throw new IOException("Unable to read " + key + ": " + existing.output());
        }
        if (existing.exitCode() == 0 && existing.output().equals(value + "\0")) return;
        String argument = windowsGitArgument(value);
        Result updated = run(git, List.of("config", "--global", "--replace-all", key, argument), environment);
        if (updated.exitCode() != 0) {
            throw new IOException("Unable to update " + key + ": " + updated.output());
        }
    }

    private static String windowsGitArgument(String value) {
        if (!System.getProperty("os.name", "").startsWith("Windows") || !value.contains("\"")) return value;
        // Windows command-line parsing requires escaped quotes inside a quoted argument.
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static Result run(String git, List<String> arguments, Map<String, String> environment) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(git);
        command.addAll(arguments);
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().putAll(environment);
        Process process = builder.start();
        try {
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return new Result(process.waitFor(), output);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Git configuration synchronization was interrupted.", exception);
        }
    }

    private record Result(int exitCode, String output) {}
}
