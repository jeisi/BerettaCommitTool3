module com.slmails.jeisi {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.controlsfx.controls;
    requires org.yaml.snakeyaml;

    opens com.slmails.jeisi to javafx.fxml;
    exports com.slmails.jeisi;
    exports com.slmails.jeisi.branch;
    exports com.slmails.jeisi.progress;
    exports com.slmails.jeisi.status;
    opens com.slmails.jeisi.branch to javafx.fxml;
}
