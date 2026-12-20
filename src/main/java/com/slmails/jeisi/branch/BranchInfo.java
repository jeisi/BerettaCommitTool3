package com.slmails.jeisi.branch;

import java.util.ArrayList;

public class BranchInfo {
    private final String repository;
    private String currentBranch = "";
    private final ArrayList<String> otherBranchList = new ArrayList<>();
    private final ArrayList<String> remoteBranchList = new ArrayList<>();

    public BranchInfo(String repository) {
        this.repository = repository;
    }

    public String getRepository() { return repository; }
    public String getCurrentBranch() { return currentBranch; }
    public void setCurrentBranch(String currentBranch) { this.currentBranch = currentBranch; }
    public ArrayList<String> getOtherBranchList() { return otherBranchList; }
    public ArrayList<String> getRemoteBranchList() { return remoteBranchList; }
}
