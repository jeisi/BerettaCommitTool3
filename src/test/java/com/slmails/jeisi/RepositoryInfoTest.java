package com.slmails.jeisi;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryInfoTest {
    @Test
    void storesCheckedStateAndDirectory() {
        RepositoryInfo info = new RepositoryInfo(true, "sample-repository");

        assertTrue(info.isChecked("Status"));
        assertEquals("sample-repository", info.getDirectory());

        info.setChecked("Status", false);
        assertFalse(info.isChecked("Status"));
        assertTrue(info.isChecked("Branch"));
    }

    @Test
    void keepsCheckedStateIndependentlyForEachTab() {
        RepositoryInfo info = new RepositoryInfo(true, "sample-repository");

        info.setChecked("Status", false);
        info.setChecked("Branch", true);

        assertFalse(info.isChecked("Status"));
        assertTrue(info.isChecked("Branch"));
        assertTrue(info.isChecked("Sync"));
    }
}
