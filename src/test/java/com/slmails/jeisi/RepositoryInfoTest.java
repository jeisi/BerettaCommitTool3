package com.slmails.jeisi;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryInfoTest {
    @Test
    void storesCheckedStateAndDirectory() {
        RepositoryInfo info = new RepositoryInfo(true, Path.of("sample-repository"));

        assertTrue(info.isChecked());
        assertEquals(Path.of("sample-repository"), info.getDirectory());

        info.setChecked(false);
        assertFalse(info.isChecked());
    }
}
