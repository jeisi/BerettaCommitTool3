package com.slmails.jeisi;

import java.util.Objects;

public class RepositoryInfo {
    private boolean checked;
    private String directory;

    public RepositoryInfo(boolean checked, String directory) {
        this.checked = checked;
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean checked) {
        this.checked = checked;
    }

    public String getDirectory() {
        return directory;
    }

    public void setDirectory(String directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }
}
