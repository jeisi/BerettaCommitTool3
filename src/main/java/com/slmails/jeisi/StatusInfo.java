package com.slmails.jeisi;

import java.util.Objects;

public class StatusInfo {
    private final char x;
    private final char y;
    private final String file;
    private final String repository;

    public StatusInfo(char x, char y, String file, String repository) {
        this.x = x;
        this.y = y;
        this.file = Objects.requireNonNull(file, "file");
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public char getX() { return x; }
    public char getY() { return y; }
    public String getFile() { return file; }
    public String getRepository() { return repository; }
}
