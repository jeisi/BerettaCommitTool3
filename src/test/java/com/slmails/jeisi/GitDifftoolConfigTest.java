package com.slmails.jeisi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GitDifftoolConfigTest {
    @TempDir Path temporaryDirectory;

    @Test
    void synchronizesOnlySelectedToolWithoutDuplicatingValues() throws Exception {
        Path global = temporaryDirectory.resolve("gitconfig");
        Map<String, String> environment = Map.of("GIT_CONFIG_GLOBAL", global.toString(), "GIT_CONFIG_NOSYSTEM", "1");
        git(environment, "config", "--global", "user.name", "Test User");
        git(environment, "config", "--global", "--add", "difftool.winmerge.path", "old");
        git(environment, "config", "--global", "--add", "difftool.winmerge.path", "older");

        AppConfig config = new AppConfig(temporaryDirectory.resolve("app.yml"));
        config.setPreferences(new AppConfig.Preferences(null,
                Map.of("git", "git", "WinMergeU", "C:\\Program Files\\WinMerge\\WinMergeU.exe", "meld", "C:/Meld.exe"),
                "winmerge", "", true));
        GitDifftoolConfig.synchronize(config, environment);
        String first = Files.readString(global);
        GitDifftoolConfig.synchronize(config, environment);
        assertEquals(first, Files.readString(global));
        assertEquals("C:/Program Files/WinMerge/WinMergeU.exe", git(environment, "config", "--global", "--get-all", "difftool.winmerge.path"));
        assertEquals("Test User", git(environment, "config", "--global", "--get", "user.name"));
        assertEquals("'C:/Program Files/WinMerge/WinMergeU.exe' -e -ub -dl \"Base - $LOCAL\""
                        + " -dr \"Mine - $REMOTE\" \"$LOCAL\" \"$REMOTE\"",
                git(environment, "config", "--global", "--get", "difftool.winmerge.cmd"));

        config.setPreferences(new AppConfig.Preferences(null, Map.of("git", "git", "meld", "C:/Meld.exe"), "meld", "", true));
        GitDifftoolConfig.synchronize(config, environment);
        assertEquals("C:/Meld.exe", git(environment, "config", "--global", "--get", "difftool.meld.path"));
    }

    private static String git(Map<String, String> environment, String... arguments) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().putAll(environment);
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        assertEquals(0, process.waitFor(), output);
        return output;
    }
}
