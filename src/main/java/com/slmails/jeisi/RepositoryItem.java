package com.slmails.jeisi;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class RepositoryItem {
    private final BooleanProperty checked = new SimpleBooleanProperty(false);
    private final StringProperty name = new SimpleStringProperty("");

    public RepositoryItem(String name) {
        this.name.set(name);
    }

    public BooleanProperty checkedProperty() { return checked; }
    public boolean isChecked() { return checked.get(); }
    public void setChecked(boolean value) { checked.set(value); }
    public StringProperty nameProperty() { return name; }
    public String getName() { return name.get(); }
}
