package com.slmails.jeisi;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Supplier;
import java.util.Objects;

/** Runs git commands concurrently across repositories and sequentially within each repository. */
public final class GitThread {
    private final Supplier<String> gitExecutable;
    private final ConcurrentMap<Path, ThreadInfo> threadsByDirectory = new ConcurrentHashMap<>();

    public GitThread(Supplier<String> gitExecutable) {
        this.gitExecutable = Objects.requireNonNull(gitExecutable, "gitExecutable");
    }

    public CompletableFuture<GitResult> execute(Path directory, List<String> command) {
        return execute(directory, command, ignored -> { });
    }

    public CompletableFuture<GitResult> execute(Path directory, List<String> command,
                                                Consumer<String> outputLineConsumer) {
        List<String> actualCommand = command;
        if (!command.isEmpty() && command.get(0).equals("git")) {
            String configuredExecutable = gitExecutable.get();
            if (configuredExecutable == null || configuredExecutable.isBlank()) {
                return CompletableFuture.failedFuture(new IOException("Git executable path is not configured."));
            }
            actualCommand = new java.util.ArrayList<>(command);
            actualCommand.set(0, configuredExecutable);
        }
        Path normalizedDirectory = directory.toAbsolutePath().normalize();
        ThreadInfo info = threadsByDirectory.computeIfAbsent(normalizedDirectory, ThreadInfo::new);
        return info.submit(actualCommand, outputLineConsumer);
    }

    public record GitResult(int exitCode, String output) {
    }

    private static final class ThreadInfo {
        private final Path directory;
        private final BlockingQueue<CommandTask> commands = new LinkedBlockingQueue<>();
        private final Thread thread;

        private ThreadInfo(Path directory) {
            this.directory = directory;
            this.thread = new Thread(this::runCommands, "git-" + directory.getFileName());
            this.thread.setDaemon(true);
            this.thread.start();
        }

        private CompletableFuture<GitResult> submit(List<String> command, Consumer<String> outputLineConsumer) {
            CompletableFuture<GitResult> result = new CompletableFuture<>();
            commands.add(new CommandTask(List.copyOf(command), result, outputLineConsumer));
            return result;
        }

        private void runCommands() {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    CommandTask task = commands.take();
                    executeCommand(task);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        private void executeCommand(CommandTask task) {
            try {
                Process process = new ProcessBuilder(task.command())
                        .directory(directory.toFile())
                        .redirectErrorStream(true)
                        .start();
                StringBuilder output = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    StringBuilder line = new StringBuilder();
                    boolean carriageReturnSeen = false;
                    int character;
                    while ((character = reader.read()) != -1) {
                        if (character == '\r') {
                            output.append('\r');
                            task.outputLineConsumer().accept(line.toString());
                            line.setLength(0);
                            carriageReturnSeen = true;
                        } else if (character == '\n') {
                            output.append('\n');
                            if (!carriageReturnSeen) task.outputLineConsumer().accept(line.toString());
                            line.setLength(0);
                            carriageReturnSeen = false;
                        } else {
                            output.append((char) character);
                            line.append((char) character);
                            carriageReturnSeen = false;
                        }
                    }
                    if (!line.isEmpty()) task.outputLineConsumer().accept(line.toString());
                }
                int exitCode = process.waitFor();
                task.result().complete(new GitResult(exitCode, output.toString()));
            } catch (IOException exception) {
                task.result().completeExceptionally(exception);
            } catch (InterruptedException exception) {
                task.result().completeExceptionally(exception);
                Thread.currentThread().interrupt();
            } catch (RuntimeException exception) {
                task.result().completeExceptionally(exception);
            }
        }
    }

    private record CommandTask(List<String> command, CompletableFuture<GitResult> result,
                               Consumer<String> outputLineConsumer) {
    }
}
