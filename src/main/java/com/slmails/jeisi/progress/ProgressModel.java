package com.slmails.jeisi.progress;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.Objects;

public final class ProgressModel {
    private final int maxValue;
    private final DoubleProperty progress = new SimpleDoubleProperty(this, "progress", 0.0);
    private final String title;
    private final StringProperty countText;
    private boolean cancelRequested;
    private boolean canceled;

    public ProgressModel(int maxValue, String title) {
        if (maxValue <= 0) throw new IllegalArgumentException("maxValue must be greater than zero");
        this.maxValue = maxValue;
        this.title = Objects.requireNonNull(title, "title");
        this.countText = new SimpleStringProperty(this, "countText", "0 / " + maxValue);
    }

    public int getMaxValue() { return maxValue; }
    public DoubleProperty progressProperty() { return progress; }
    public double getProgress() { return progress.get(); }
    public void setProgress(double value) { progress.set(value); }
    public void setCurrentValue(int currentValue) {
        int boundedValue = Math.max(0, Math.min(currentValue, maxValue));
        countText.set(boundedValue + " / " + maxValue);
        progress.set((double) boundedValue / maxValue);
    }
    public String getTitle() { return title; }
    public StringProperty countTextProperty() { return countText; }
    public String getCountText() { return countText.get(); }
    public void setCountText(String value) { countText.set(Objects.requireNonNull(value, "countText")); }
    public boolean isCancelRequested() { return cancelRequested; }
    public void setCancelRequested(boolean value) { cancelRequested = value; }
    public boolean isCanceled() { return canceled; }
    public void setCanceled(boolean value) { canceled = value; }
}
