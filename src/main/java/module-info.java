module com.slmails.jeisi {
    requires javafx.controls;
    requires javafx.fxml;

    opens com.slmails.jeisi to javafx.fxml;
    exports com.slmails.jeisi;
}
