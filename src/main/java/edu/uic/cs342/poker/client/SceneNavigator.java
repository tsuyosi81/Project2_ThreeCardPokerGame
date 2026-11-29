package edu.uic.cs342.poker.client;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;

import java.io.IOException;

/** Switches between the client screens. Each controller is given the ClientContext. */
public class SceneNavigator {
    private static final String BASE = "/edu/uic/cs342/poker/client/";

    private final Scene scene;
    private final ClientContext context;
    private Screen current;

    public SceneNavigator(Scene scene, ClientContext context) {
        this.scene = scene;
        this.context = context;
    }

    public Screen current() {
        return current;
    }

    public void show(Screen screen) {
        if (screen == current) {
            return;
        }
        // the old screen's controller stops listening
        context.state().clearListeners();
        FXMLLoader loader = new FXMLLoader(SceneNavigator.class.getResource(BASE + screen.fxml()));
        loader.setControllerFactory(type -> {
            try {
                return type.getConstructor(ClientContext.class).newInstance(context);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Controller " + type.getName() + " needs a ClientContext constructor", e);
            }
        });
        Parent root;
        try {
            root = loader.load();
        } catch (IOException e) {
            throw new IllegalStateException("Could not load " + screen.fxml(), e);
        }
        scene.setRoot(root);
        current = screen;
    }
}
