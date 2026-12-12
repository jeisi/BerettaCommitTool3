package com.slmails.jeisi;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryItemTest {
    @Test
    void keepsRepositoryNameAndSelection() {
        RepositoryItem item = new RepositoryItem("sample-repo");
        assertEquals("sample-repo", item.getName());
        assertFalse(item.isChecked());

        item.setChecked(true);
        assertTrue(item.isChecked());
    }
}
