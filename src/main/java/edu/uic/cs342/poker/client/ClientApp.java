package edu.uic.cs342.poker.client;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.function.Supplier;

/** Starts a poker client window. Run with: mvn javafx:run@client (once per player). */
public class ClientApp extends Application {
    private ClientContext context;

    @Override
    public void start(Stage stage) {
        context = showClient(stage, SocketServerConnection::new);
    }

    /**
     * Builds the client on a stage. Tests call this with a fake connection
     * so they don't need a real server.
     */
    public static ClientContext showClient(Stage stage, Supplier<ServerConnection> connectionFactory) {
        ClientContext ctx = new ClientContext(connectionFactory);
        Scene scene = new Scene(new StackPane(), 1040, 760);
        scene.getStylesheets().add(ClientApp.class.getResource("/edu/uic/cs342/poker/css/client.css").toExternalForm());
        SceneNavigator navigator = new SceneNavigator(scene, ctx);
        ctx.setNavigator(navigator);
        navigator.show(Screen.START);
        stage.setTitle("Three Card Poker");
        stage.setScene(scene);
        stage.setMinWidth(940);
        stage.setMinHeight(700);
        stage.show();
        return ctx;
    }

    @Override
    public void stop() {
        if (context != null) {
            context.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
