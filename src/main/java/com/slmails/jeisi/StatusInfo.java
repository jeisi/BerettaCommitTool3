package com.slmails.jeisi;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.Objects;

public class StatusInfo {
    private final StringProperty x;
    private final StringProperty y;
    private final StringProperty file;
    private final StringProperty repository;

    public StatusInfo(char x, char y, String file, String repository) {
        this(String.valueOf(x), String.valueOf(y), file, repository);
    }

    public StatusInfo(String x, String y, String file, String repository) {
        this.x = new SimpleStringProperty(this, "x", Objects.requireNonNull(x, "x"));
        this.y = new SimpleStringProperty(this, "y", Objects.requireNonNull(y, "y"));
        this.file = new SimpleStringProperty(this, "file", Objects.requireNonNull(file, "file"));
        this.repository = new SimpleStringProperty(this, "repository", Objects.requireNonNull(repository, "repository"));
    }

    public StringProperty xProperty() { return x; }
    public StringProperty yProperty() { return y; }
    public StringProperty fileProperty() { return file; }
    public StringProperty repositoryProperty() { return repository; }

    // Keep the character accessors for status action eligibility checks and existing callers.
    public char getX() { return x.get().charAt(0); }
    public char getY() { return y.get().charAt(0); }
    public String getFile() { return file.get(); }
    public String getRepository() { return repository.get(); }

    public void update(String x, String y, String file) {
        this.x.set(Objects.requireNonNull(x, "x"));
        this.y.set(Objects.requireNonNull(y, "y"));
        this.file.set(Objects.requireNonNull(file, "file"));
    }
}
