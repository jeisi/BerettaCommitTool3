package com.slmails.jeisi;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreferenceDialogDefaultsTest {
    @Test
    void choosesLeftmostConfiguredToolWhenNothingIsSelected() {
        Map<String, String> paths = Map.of(
                "WinMergeU", "",
                "meld", "/usr/bin/meld",
                "p4merge", "/usr/bin/p4merge");

        assertEquals("meld", PreferenceDialog.initialToolSelection("", paths));
    }

    @Test
    void keepsSelectedToolWhenItsPathIsConfiguredAndFallsBackWhenItIsNot() {
        Map<String, String> paths = Map.of(
                "WinMergeU", "",
                "meld", "/usr/bin/meld",
                "p4merge", "/usr/bin/p4merge");

        assertEquals("p4merge", PreferenceDialog.initialToolSelection("p4merge", paths));
        assertEquals("meld", PreferenceDialog.initialToolSelection("winmerge", paths));
    }

    @Test
    void leavesToolUnselectedWhenNoProgramPathIsConfigured() {
        Map<String, String> paths = Map.of("WinMergeU", "", "meld", " ", "p4merge", "");

        assertEquals("", PreferenceDialog.initialToolSelection("", paths));
    }

    @Test
    void checksRemoveCommentsByDefaultButHonorsExplicitFalse() {
        AppConfig appConfig = new AppConfig(null);
        assertTrue(appConfig.getPreferences().removeMergeMessageComments());

        appConfig.setPreferences(new AppConfig.Preferences(null, Map.of(), "", "", false));

        assertFalse(appConfig.getPreferences().removeMergeMessageComments());
    }
}
