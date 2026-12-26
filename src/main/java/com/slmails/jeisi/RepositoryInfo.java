package com.slmails.jeisi;

import com.slmails.jeisi.branch.BranchInfo;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.nio.file.Path;

public class RepositoryInfo {
    private final Map<String, Boolean> checkedByTab = new HashMap<>();
    private final boolean defaultChecked;
    private String directory;
    private final Path parentDirectory;
    private Path fullPath;
    private BranchInfo branchInfo;

    public RepositoryInfo(boolean checked, String directory) {
        this(checked, directory, Path.of(".").toAbsolutePath().normalize());
    }

    public RepositoryInfo(boolean checked, String directory, Path parentDirectory) {
        this.defaultChecked = checked;
        this.parentDirectory = Objects.requireNonNull(parentDirectory, "parentDirectory").toAbsolutePath().normalize();
        this.directory = Objects.requireNonNull(directory, "directory");
        this.fullPath = this.parentDirectory.resolve(directory).normalize();
    }

    public boolean isChecked(String tab) {
        return checkedByTab.getOrDefault(Objects.requireNonNull(tab, "tab"), defaultChecked);
    }

    public void setChecked(String tab, boolean checked) {
        checkedByTab.put(Objects.requireNonNull(tab, "tab"), checked);
    }

    public String getDirectory() {
        return directory;
    }

    public void setDirectory(String directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.fullPath = parentDirectory.resolve(directory).normalize();
    }

    public Path getFullPath() {
        return fullPath;
    }

    public BranchInfo getBranchInfo() {
        return branchInfo;
    }

    public void setBranchInfo(BranchInfo branchInfo) {
        this.branchInfo = branchInfo;
    }
}
