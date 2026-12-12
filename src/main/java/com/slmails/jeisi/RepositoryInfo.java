package com.slmails.jeisi;

import java.nio.file.Path;
import java.util.Objects;

public class RepositoryInfo {
    private boolean m_bChecked;
    private Path m_dir;

    public RepositoryInfo(boolean checked, Path directory) {
        this.m_bChecked = checked;
        this.m_dir = Objects.requireNonNull(directory, "directory");
    }

    public boolean isChecked() {
        return m_bChecked;
    }

    public void setChecked(boolean checked) {
        this.m_bChecked = checked;
    }

    public Path getDirectory() {
        return m_dir;
    }

    public void setDirectory(Path directory) {
        this.m_dir = Objects.requireNonNull(directory, "directory");
    }
}
