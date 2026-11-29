package edu.uic.cs342.poker.server;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Starts the poker server window. Run with: mvn javafx:run@server */
public class ServerApp extends Application {
    private ServerController controller;

    @Override
    public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(ServerApp.class.getResource("/edu/uic/cs342/poker/server/server.fxml"));
        Parent root = loader.load();
        controller = loader.getController();
        Scene scene = new Scene(root, 980, 640);
        scene.getStylesheets().add(ServerApp.class.getResource("/edu/uic/cs342/poker/server/server.css").toExternalForm());
        stage.setTitle("Three Card Poker Server");
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        // window closed: stop the server so clients get GOODBYE
        if (controller != null) {
            controller.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
