package edu.uic.cs342.poker.client;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TestFX tests for the client window. The client is started with a FakeServerConnection,
 * so every "server message" is sent by the test itself: no real server, no network timing.
 */
@ExtendWith(ApplicationExtension.class)
class ClientUiTest {
    private FakeServerConnection fake;

    @Start
    void start(Stage stage) {
        fake = new FakeServerConnection();
        ClientApp.showClient(stage, () -> fake);
    }

    // ---------- helpers ----------

    private void server(String... lines) {
        for (String line : lines) {
            fake.serverSends(line);
        }
        WaitForAsyncUtils.waitForFxEvents();
    }

    /** The app opens on the Start screen; Start Game goes to the Connection screen. */
    private void openConnect(FxRobot robot) {
        robot.clickOn("#startButton");
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void connectAs(FxRobot robot, String name) {
        openConnect(robot);
        robot.clickOn("#nameField").write(name);
        robot.clickOn("#connectButton");
        WaitForAsyncUtils.waitForFxEvents();
        server("WELCOME|101|" + name, "STATE|BETTING|0|0|0|0|false|Welcome. Place your bets.");
    }

    private void dealCards(FxRobot robot) {
        robot.clickOn("#anteField").write("10");
        robot.clickOn("#pairPlusField").write("5");
        robot.clickOn("#betButton");
        server("CARDS|KH,KS,4D|Pair", "STATE|DECIDING|10|5|0|0|false|Your cards are dealt.");
    }

    private static void setText(FxRobot robot, String query, String text) {
        TextField f = robot.lookup(query).queryAs(TextField.class);
        robot.interact(() -> f.setText(text));
    }

    private static Button button(FxRobot robot, String id) {
        return robot.lookup(id).queryButton();
    }

    private static String label(FxRobot robot, String id) {
        return robot.lookup(id).queryAs(Label.class).getText();
    }

    private static boolean exists(FxRobot robot, String id) {
        return robot.lookup(id).tryQuery().isPresent();
    }

    // ---------- start screen ----------

    @Test
    void appOpensOnStartScreenAndStartGameOpensConnectScreen(FxRobot robot) {
        assertTrue(exists(robot, "#startButton"));
        assertFalse(exists(robot, "#connectButton"));
        robot.clickOn("#startButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(exists(robot, "#connectButton"));
        assertFalse(exists(robot, "#startButton"));
    }

    @Test
    void howToPlayOpensRulesPanelAndCloseHidesIt(FxRobot robot) {
        Node panel = robot.lookup("#rulesPanel").query();
        assertFalse(panel.isVisible());
        robot.clickOn("#howToPlayButton");
        assertTrue(panel.isVisible());
        robot.clickOn("#closeRulesButton");
        assertFalse(panel.isVisible());
        assertTrue(exists(robot, "#startButton"));
    }

    // ---------- connection screen ----------

    @Test
    void connectButtonIsDisabledUntilANameIsEntered(FxRobot robot) {
        openConnect(robot);
        assertTrue(button(robot, "#connectButton").isDisabled());
        robot.clickOn("#nameField").write("Alex");
        assertFalse(button(robot, "#connectButton").isDisabled());
    }

    @Test
    void badPortDisablesConnectAndExplainsWhy(FxRobot robot) {
        openConnect(robot);
        robot.clickOn("#nameField").write("Alex");
        setText(robot, "#portField", "80");
        assertTrue(button(robot, "#connectButton").isDisabled());
        assertEquals("Enter a port from 1024 to 65535", label(robot, "#portHint"));
    }

    // ---------- navigation ----------

    @Test
    void welcomeFromServerOpensTheGameScreen(FxRobot robot) {
        connectAs(robot, "Alex");
        assertTrue(fake.sent.contains("JOIN|Alex"));
        assertTrue(exists(robot, "#betButton"));
        assertFalse(exists(robot, "#connectButton"));
        assertTrue(label(robot, "#playerLabel").contains("Alex"));
    }

    @Test
    void resultOpensResultsScreenAndNewRoundGoesBack(FxRobot robot) {
        connectAs(robot, "Alex");
        dealCards(robot);
        robot.clickOn("#playButton");
        assertEquals("PLAY", fake.lastSent());
        server("RESULT|WIN|Pair|QC,9D,5S|Queen-high|true|10|10|5|25|25",
                "STATE|ROUND_OVER|10|5|10|25|false|Round over.");

        assertEquals("YOU WIN", label(robot, "#bannerTag"));
        assertEquals("$25", label(robot, "#winningsLabel"));

        robot.clickOn("#newRoundButton");
        assertEquals("NEW_ROUND", fake.lastSent());
        assertTrue(exists(robot, "#betButton"));
    }

    @Test
    void disconnectSendsQuitAndReturnsToConnectScreen(FxRobot robot) {
        connectAs(robot, "Alex");
        robot.clickOn("#disconnectButton");
        assertTrue(fake.sent.contains("QUIT"));
        assertTrue(fake.disconnected);
        assertTrue(exists(robot, "#connectButton"));
    }

    // ---------- betting controls ----------

    @Test
    void placeBetIsDisabledForAnInvalidAnte(FxRobot robot) {
        connectAs(robot, "Alex");
        robot.clickOn("#anteField").write("40");
        assertTrue(button(robot, "#betButton").isDisabled());
        assertTrue(label(robot, "#statusText").contains("between $5 and $25"));

        setText(robot, "#anteField", "10");
        assertFalse(button(robot, "#betButton").isDisabled());
    }

    @Test
    void playAndFoldAreOnlyEnabledAfterTheServerDealsCards(FxRobot robot) {
        connectAs(robot, "Alex");
        assertTrue(button(robot, "#playButton").isDisabled());
        assertTrue(button(robot, "#foldButton").isDisabled());

        dealCards(robot);
        assertFalse(button(robot, "#playButton").isDisabled());
        assertFalse(button(robot, "#foldButton").isDisabled());
        assertTrue(button(robot, "#betButton").isDisabled());
        assertTrue(robot.lookup("#anteField").query().isDisabled());
        assertEquals("Play $10", button(robot, "#playButton").getText());
        assertEquals("Pair", label(robot, "#handNameLabel"));
    }

    @Test
    void placeBetSendsBetAndWaitsForTheServer(FxRobot robot) {
        connectAs(robot, "Alex");
        robot.clickOn("#anteField").write("10");
        robot.clickOn("#pairPlusField").write("5");
        robot.clickOn("#betButton");

        assertEquals("BET|10|5", fake.lastSent());
        assertTrue(button(robot, "#betButton").isDisabled());
        assertTrue(label(robot, "#statusText").contains("Waiting for the server"));
    }

    // ---------- server messages and connection errors ----------

    @Test
    void serverErrorIsShownAndPlayerCanTryAgain(FxRobot robot) {
        connectAs(robot, "Alex");
        robot.clickOn("#anteField").write("10");
        robot.clickOn("#betButton");
        server("ERROR|INVALID_BET|Ante must be between $5 and $25.");

        assertEquals("REJECTED", label(robot, "#statusTag"));
        assertTrue(label(robot, "#statusText").contains("Ante must be between $5 and $25."));
        assertFalse(button(robot, "#betButton").isDisabled());
    }

    @Test
    void failedConnectionShowsErrorOnConnectScreen(FxRobot robot) {
        fake.failNextConnect = true;
        openConnect(robot);
        robot.clickOn("#nameField").write("Alex");
        robot.clickOn("#connectButton");
        WaitForAsyncUtils.waitForFxEvents();

        Node box = robot.lookup("#errorBox").query();
        assertTrue(box.isVisible());
        assertTrue(label(robot, "#errorText").contains("Could not connect to localhost:5555"));
        assertEquals("Try Again", button(robot, "#connectButton").getText());
    }

    @Test
    void takenNameKeepsPlayerOnConnectScreen(FxRobot robot) {
        openConnect(robot);
        robot.clickOn("#nameField").write("Alex");
        robot.clickOn("#connectButton");
        WaitForAsyncUtils.waitForFxEvents();
        server("ERROR|NAME_TAKEN|Another player called \"Alex\" is already connected.");

        assertTrue(exists(robot, "#connectButton"));
        assertEquals("The server rejected your name.", label(robot, "#errorTitle"));
        assertEquals("Choose a different name", label(robot, "#nameHint"));
    }

    @Test
    void lostConnectionShowsBannerDisablesActionsAndCanReconnect(FxRobot robot) {
        connectAs(robot, "Alex");
        fake.dropConnection();
        WaitForAsyncUtils.waitForFxEvents();

        assertTrue(robot.lookup("#lostBanner").query().isVisible());
        assertTrue(button(robot, "#betButton").isDisabled());
        assertTrue(label(robot, "#connectionPill").contains("Disconnected"));

        robot.clickOn("#reconnectButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(2, fake.connectCount);
        assertEquals("JOIN|Alex", fake.lastSent());
    }
}
