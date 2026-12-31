package com.slmails.jeisi;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppConfigProgramPathTest {
    @Test
    void buildsWindowsCandidatesForAllConfiguredPrograms() throws Exception {
        Path programFiles = Files.createTempDirectory("program-files");
        Path programFilesX86 = Files.createTempDirectory("program-files-x86");
        Path inferredX86 = Path.of(programFiles + " (x86)");
        Path localAppData = Files.createTempDirectory("local-app-data");
        Path systemDrive = Files.createTempDirectory("system-drive");
        Map<String, String> environment = Map.of(
                "ProgramFiles", programFiles.toString(),
                "ProgramFiles(x86)", programFilesX86.toString(),
                "LOCALAPPDATA", localAppData.toString(),
                "SystemDrive", systemDrive.toString());

        assertEquals(List.of(
                        programFiles.resolve("Git/cmd/git.exe"),
                        programFilesX86.resolve("Git/cmd/git.exe"),
                        inferredX86.resolve("Git/cmd/git.exe"),
                        localAppData.resolve("Programs/Git/cmd/git.exe")),
                AppConfig.windowsProgramCandidates("git", environment));
        assertEquals(List.of(
                        programFiles.resolve("Git/cmd/gitk.exe"),
                        programFilesX86.resolve("Git/cmd/gitk.exe"),
                        inferredX86.resolve("Git/cmd/gitk.exe"),
                        localAppData.resolve("Programs/Git/cmd/gitk.exe")),
                AppConfig.windowsProgramCandidates("gitk", environment));
        assertEquals(List.of(
                        programFiles.resolve("WinMerge/WinMergeU.exe"),
                        programFilesX86.resolve("WinMerge/WinMergeU.exe"),
                        inferredX86.resolve("WinMerge/WinMergeU.exe"),
                        localAppData.resolve("Programs/WinMerge/WinMergeU.exe")),
                AppConfig.windowsProgramCandidates("WinMergeU", environment));
        assertEquals(List.of(
                        programFiles.resolve("Meld/Meld.exe"),
                        programFilesX86.resolve("Meld/Meld.exe"),
                        inferredX86.resolve("Meld/Meld.exe"),
                        localAppData.resolve("Programs/Meld/Meld.exe")),
                AppConfig.windowsProgramCandidates("meld", environment));
        assertEquals(List.of(
                        programFiles.resolve("Perforce/p4merge.exe"),
                        programFilesX86.resolve("Perforce/p4merge.exe"),
                        inferredX86.resolve("Perforce/p4merge.exe"),
                        systemDrive.resolve("Perforce/p4merge.exe")),
                AppConfig.windowsProgramCandidates("p4merge", environment));
    }

    @Test
    void infersX86FromUppercaseProgramFilesWhenMissing() throws Exception {
        Path programFiles = Files.createTempDirectory("program-files");
        Path inferredX86 = Path.of(programFiles + " (x86)");
        Path executable = inferredX86.resolve("WinMerge/WinMergeU.exe");
        Files.createDirectories(executable.getParent());
        Files.createFile(executable);
        Map<String, String> environment = Map.of("PROGRAMFILES", programFiles.toString());

        assertEquals(List.of(programFiles.resolve("WinMerge/WinMergeU.exe"), executable),
                AppConfig.windowsProgramCandidates("WinMergeU", environment));
        assertEquals(executable.toString(), AppConfig.resolveProgramPath("", "WinMergeU", true, environment));
    }

    @Test
    void skipsMissingEnvironmentRootsAndUnknownPrograms() {
        assertEquals(List.of(), AppConfig.windowsProgramCandidates("unknown", Map.of()));
        assertEquals(List.of(), AppConfig.windowsProgramCandidates("git", Map.of()));
    }

    @Test
    void acceptsFirstExistingCandidateInConfiguredOrder() throws Exception {
        Path earlier = Files.createTempDirectory("earlier-candidate").resolve("git.exe");
        Path later = Files.createTempDirectory("later-candidate").resolve("git.exe");
        Files.createFile(later);

        assertEquals(later.toString(), AppConfig.firstExistingProgramCandidate(List.of(earlier, later)));
        assertEquals("", AppConfig.firstExistingProgramCandidate(List.of(earlier)));
    }

    @Test
    void usesFirstExistingPathFromWhereOutput() throws Exception {
        Path first = Files.createTempDirectory("where-first").resolve("git.exe");
        Path second = Files.createTempDirectory("where-second").resolve("git.exe");
        Path programFiles = Files.createTempDirectory("program-files");
        Path fallback = programFiles.resolve("Git/cmd/git.exe");
        Files.createFile(first);
        Files.createFile(second);
        Files.createDirectories(fallback.getParent());
        Files.createFile(fallback);
        Map<String, String> environment = Map.of("ProgramFiles", programFiles.toString());

        assertEquals(first.toString(), AppConfig.firstValidPath(first + System.lineSeparator() + second, true));
        assertTrue(AppConfig.firstValidPath("missing.exe", true).isEmpty());
        assertEquals(first.toString(), AppConfig.resolveProgramPath(first.toString(), "git", true, environment));
        assertEquals(fallback.toString(), AppConfig.resolveProgramPath("missing.exe", "git", true, environment));
        assertEquals("", AppConfig.resolveProgramPath("missing.exe", "git", false, environment));
    }
}
