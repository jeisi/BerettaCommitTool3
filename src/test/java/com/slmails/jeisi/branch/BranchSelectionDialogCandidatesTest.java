package com.slmails.jeisi.branch;

import com.slmails.jeisi.AppConfig;
import com.slmails.jeisi.RepositoryInfo;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BranchSelectionDialogCandidatesTest {
    @Test
    void changeCandidatesAreCommonNonCurrentLocalAndNormalizedRemoteBranches() {
        ArrayList<RepositoryInfo> repositories = repositories();
        BranchSelectionDialog dialog = dialog(BranchSelectionType.CHANGE);

        assertEquals(List.of("develop", "feature/shared"), dialog.findBranches(repositories));
    }

    @Test
    void deleteLocalCandidatesAreCommonLocalBranches() {
        ArrayList<RepositoryInfo> repositories = repositories();
        BranchSelectionDialog dialog = dialog(BranchSelectionType.DELETE_LOCAL);

        assertEquals(List.of("develop"), dialog.findBranches(repositories));
    }

    @Test
    void deleteRemoteCandidatesAreCommonRemoteBranches() {
        ArrayList<RepositoryInfo> repositories = repositories();
        BranchSelectionDialog dialog = dialog(BranchSelectionType.DELETE_REMOTE);

        assertEquals(List.of("remotes/origin/develop", "remotes/origin/feature/shared"),
                dialog.findBranches(repositories));
    }

    @Test
    void ignoresUncheckedRepositoriesWhenBuildingIntersection() {
        ArrayList<RepositoryInfo> repositories = repositories();
        BranchInfo uncheckedOnly = new BranchInfo("unchecked");
        uncheckedOnly.getOtherBranchList().add("unchecked-only");
        RepositoryInfo uncheckedRepository = new RepositoryInfo(true, "unchecked");
        uncheckedRepository.setChecked("Branch", false);
        uncheckedRepository.setBranchInfo(uncheckedOnly);
        repositories.add(uncheckedRepository);

        assertEquals(List.of("develop", "feature/shared"), dialog(BranchSelectionType.CHANGE).findBranches(repositories));
    }

    @Test
    void returnsNoCandidatesWhenNoRepositoriesAreChecked() {
        ArrayList<RepositoryInfo> repositories = repositories();
        repositories.forEach(repository -> repository.setChecked("Branch", false));

        assertEquals(List.of(), dialog(BranchSelectionType.CHANGE).findBranches(repositories));
    }

    private static BranchSelectionDialog dialog(BranchSelectionType selectionType) {
        return new BranchSelectionDialog(new ArrayList<>(), selectionType, new AppConfig(null), null);
    }

    private static ArrayList<RepositoryInfo> repositories() {
        ArrayList<RepositoryInfo> repositories = new ArrayList<>();

        BranchInfo firstInfo = new BranchInfo("first");
        firstInfo.setCurrentBranch("main");
        firstInfo.getOtherBranchList().addAll(List.of("develop", "first-only"));
        firstInfo.getRemoteBranchList().addAll(List.of(
                "remotes/origin/develop", "remotes/origin/feature/shared", "remotes/origin/first-remote-only"));
        RepositoryInfo first = new RepositoryInfo(true, "first");
        first.setBranchInfo(firstInfo);
        repositories.add(first);

        BranchInfo secondInfo = new BranchInfo("second");
        secondInfo.setCurrentBranch("stable");
        secondInfo.getOtherBranchList().add("develop");
        secondInfo.getRemoteBranchList().addAll(List.of(
                "remotes/origin/develop", "remotes/origin/feature/shared", "remotes/origin/second-remote-only"));
        RepositoryInfo second = new RepositoryInfo(true, "second");
        second.setBranchInfo(secondInfo);
        repositories.add(second);

        return repositories;
    }
}
