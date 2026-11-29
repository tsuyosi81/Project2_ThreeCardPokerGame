module edu.uic.cs342.poker {
    requires javafx.controls;
    requires javafx.fxml;

    exports edu.uic.cs342.poker.model;
    exports edu.uic.cs342.poker.logic;
    exports edu.uic.cs342.poker.protocol;
    exports edu.uic.cs342.poker.server;
    exports edu.uic.cs342.poker.client;

    // FXMLLoader needs reflective access to the controllers
    opens edu.uic.cs342.poker.server to javafx.fxml;
    opens edu.uic.cs342.poker.client to javafx.fxml;
}
