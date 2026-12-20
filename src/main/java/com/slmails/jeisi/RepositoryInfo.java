package com.slmails.jeisi;

import com.slmails.jeisi.branch.BranchInfo;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class RepositoryInfo {
    private final Map<String, Boolean> checkedByTab = new HashMap<>();
    private final boolean defaultChecked;
    private String directory;
    private BranchInfo branchInfo;

    public RepositoryInfo(boolean checked, String directory) {
        this.defaultChecked = checked;
        this.directory = Objects.requireNonNull(directory, "directory");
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
    }

    public BranchInfo getBranchInfo() {
        return branchInfo;
    }

    public void setBranchInfo(BranchInfo branchInfo) {
        this.branchInfo = branchInfo;
    }
}
