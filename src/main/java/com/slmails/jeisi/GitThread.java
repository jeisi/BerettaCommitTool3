package com.slmails.jeisi;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.LinkedBlockingQueue;

/** Runs git commands concurrently across repositories and sequentially within each repository. */
public final class GitThread {
    private final ConcurrentMap<Path, ThreadInfo> threadsByDirectory = new ConcurrentHashMap<>();

    public CompletableFuture<GitResult> execute(Path directory, List<String> command) {
        Path normalizedDirectory = directory.toAbsolutePath().normalize();
        ThreadInfo info = threadsByDirectory.computeIfAbsent(normalizedDirectory, ThreadInfo::new);
        return info.submit(command);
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

        private CompletableFuture<GitResult> submit(List<String> command) {
            CompletableFuture<GitResult> result = new CompletableFuture<>();
            commands.add(new CommandTask(List.copyOf(command), result));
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
                String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                int exitCode = process.waitFor();
                task.result().complete(new GitResult(exitCode, output));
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

    private record CommandTask(List<String> command, CompletableFuture<GitResult> result) {
    }
}
