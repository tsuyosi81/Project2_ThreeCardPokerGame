# Three Card Poker — CS 342 Project 3 (Networked)

Two JavaFX programs in one Maven project:

- **Poker Server**: accepts TCP connections, runs every player's game, and shows connected clients and a live log.
- **Poker Client**: connects to the server, lets one player bet, play and fold, and shows the results the server sends.

Each client plays its own hand against the server's dealer. The server decides every result; the client only displays them.

## Requirements
- JDK 25
- Maven 3.9+

## Build, test, run

```bash
mvn clean compile        # build once
mvn test                 # TestFX client tests + JUnit tests (opens test windows briefly)

mvn javafx:run@server    # terminal 1: the server window
mvn javafx:run@client    # terminals 2, 3, 4: one client window each
```

In the server window, press **Start Server** (default port 5555). In each client, press **Start Game**, keep `localhost` and `5555`, type a name, and press **Connect**.
To play across computers, use the server computer's IP address as the host.

### Demonstration checklist
1. `mvn javafx:run@server`, then **Start Server**.
2. Start three clients with `mvn javafx:run@client`, press **Start Game** in each, and connect them as three different names. All three appear in **Connected clients**.
3. Play a round in each client: Ante (and optional Pair Plus) → **Place Bet** → **Play** or **Fold** → Results → **New Round**.
4. Press **Disconnect** in one client. It leaves the server's list; the other two keep playing.
5. Connect that client again (same or new name).
6. Press **Stop Server**. Every client shows the red *Connection lost* banner with the server's reason, and its game buttons are disabled.

## Project layout

```
src/main/java/edu/uic/cs342/poker/
├── model/      Card, Deck, Dealer, Player                 (from Project 2)
├── logic/      ThreeCardLogic                             (from Project 2)
├── protocol/   Protocol, Message                          shared message format
├── server/     ServerApp, ServerController                JavaFX server window
│               PokerServer                                accept thread
│               ClientHandler                              one thread per client
│               ClientRegistry, ClientInfo                 thread-safe client list
│               GameSession, SessionPhase, RoundResult     one player's game
│               ServerEvents, LogType                      networking → UI callbacks
└── client/     ClientApp, SceneNavigator, Screen          startup and screen switching
                StartController, ConnectController,
                GameController, ResultsController,
                CardView, Money                            the four screens
                ClientContext, ClientGameState, ResultView client-side state
                ServerConnection, SocketServerConnection   networking (worker threads)
                ConnectionListener, MessageProcessor       network → JavaFX thread
src/main/resources/edu/uic/cs342/poker/
├── server/     server.fxml, server.css
├── client/     start.fxml, connect.fxml, game.fxml, results.fxml
└── css/        client.css
src/test/java/edu/uic/cs342/poker/
├── client/     ClientUiTest (14 TestFX tests), FakeServerConnection
├── server/     GameSessionTest, ClientRegistryTest
├── protocol/   ProtocolTest
├── logic/      ThreeCardLogicTest                         (from Project 2)
└── model/      DeckDealerTest                             (from Project 2)
docs/
├── PROTOCOL.md                                            message specification
├── UML_Server.pdf, UML_Client.pdf                         final class diagrams (important members only)
└── uml-server.mmd, uml-client.mmd                         diagram sources (Mermaid)
```

## Communication protocol
Text lines over TCP: one message per line, fields separated by `|`. Full specification with every message, error code and an example session: **[docs/PROTOCOL.md](docs/PROTOCOL.md)**.

| Client → Server | Server → Client |
|---|---|
| `JOIN|name`, `BET|ante|pairPlus`, `PLAY`, `FOLD`, `NEW_ROUND`, `QUIT` | `WELCOME|id|name`, `STATE|…`, `CARDS|…`, `RESULT|…`, `ERROR|code|text`, `GOODBYE|reason` |

## Game rules (same as Project 2)
- Ante $5–$25. Pair Plus optional, $5–$25. Play bet = Ante. Fold loses Ante and Pair Plus.
- Dealer needs Queen-high or better. If not, the Play bet is returned and the Ante stays for the next hand.
- Dealer qualifies: player wins → Ante and Play pay 1:1; dealer wins → both lost; tie → both returned.
- Pair Plus pays 40:1, 30:1, 6:1, 3:1, 1:1 (straight flush down to pair), whatever the dealer has.
- Winnings add up across rounds for as long as the player stays connected.

## Threads at a glance

| Program | Thread | What it does |
|---|---|---|
| Server | JavaFX Application Thread | Draws the window, handles Start/Stop clicks, applies updates posted with `Platform.runLater` |
| Server | `accept-thread` (one) | `ServerSocket.accept()` loop; makes a `ClientHandler` and a new thread for every connection |
| Server | `client-101`, `client-102`, … (one per client) | Reads that client's lines, runs its `GameSession`, sends replies |
| Server | `stop-thread` | Closes the server socket and every client socket when **Stop** is pressed |
| Client | JavaFX Application Thread | Draws the screens; owns `ClientGameState` |
| Client | `client-network` | Connects (5-second timeout), then reads server lines until the socket closes |
| Client | `client-writer` | Sends queued lines in order |

## Concurrency and synchronization design

**1. Why are worker threads necessary in both applications?**
Socket calls block. `accept()` waits until someone connects, `readLine()` waits until a message arrives, and `connect()` or a write can stall on a slow or dead network. JavaFX does all drawing and event handling on one thread, so a blocking call there freezes the whole window. The server needs even more threads: a separate accept thread so it can take new players while others play, and one thread per client so a slow or silent player never holds up anyone else.

**2. How does the client prevent networking operations from blocking JavaFX?**
Controllers never touch the socket. They call `ClientContext`, which calls `ServerConnection`, and nothing on that path blocks. `SocketServerConnection.connect()` only starts the `client-network` thread and returns at once (about 9 ms in testing). That thread connects, then loops on `readLine()`. `send()` only puts the line on a single-thread `ExecutorService` (`client-writer`), so writes happen in order off the JavaFX thread. Every event from those threads goes to `MessageProcessor`, which wraps it in `Platform.runLater`, so `ClientGameState` and the screens are only ever changed on the JavaFX thread. While waiting for a reply, the buttons are disabled and the status bar says "Waiting for the server…", but the window keeps responding.

**3. How does the server manage multiple simultaneous clients?**
`PokerServer` runs the accept loop on `accept-thread`. Each accepted socket gets an id from an `AtomicInteger` (starting at 101), a `ClientHandler`, and its own thread. Each `ClientHandler` owns a `GameSession` with its own `Player`, `Dealer` and `Deck`. Only that client's thread uses it, so games can't interfere with each other, and messages are only written to that client's socket, so nobody sees another player's cards. Every handler is added to the shared `ClientRegistry` so the window can list them and Stop can close them all.

**4. Which server objects contain shared mutable state?**
- `ClientRegistry`: the accept thread adds clients, every client thread claims names and removes itself, and the JavaFX and stop threads read it or close everyone.
- `PokerServer.running` and `serverSocket`: written by the stop thread, read by the accept thread. Both are `volatile`.
- `PokerServer.nextId`: an `AtomicInteger`.
- Each `ClientHandler`'s output stream: its own thread sends replies, and Stop sends `GOODBYE` from another thread. `send()` is `synchronized`, so two lines never mix.
- Each `ClientHandler`'s summary fields (`playerName`, `winnings`, `phaseText`): written by its thread, read when the registry makes a snapshot. All are `volatile`.
- The server window's lists: changed only on the JavaFX thread, because `ServerController` wraps every `ServerEvents` callback in `Platform.runLater`.

Not shared: each `GameSession`, `Player`, `Dealer` and `Deck`. Each belongs to exactly one client thread.

**5. What thread-safety strategy was used for the client registry?**
Synchronized methods on one lock. The map is a plain `HashMap` that is private to `ClientRegistry`, and every method that touches it (`add`, `remove`, `find`, `count`, `claimName`, `snapshot`) is `synchronized`. Steps that must happen together are inside one method. `claimName()` checks that no one else has the name *and* sets it in a single step, so two clients can never both get "Alex" (`ClientRegistryTest` checks this with 40 threads racing for the same name). The map is never handed out. `snapshot()` returns a sorted copy of `ClientInfo` records, so the UI can loop over it while clients come and go. `closeAll()` copies the handlers while holding the lock and then sends `GOODBYE` and closes sockets *after* releasing it, so the lock is never held during slow network I/O.

**6. Why would an unprotected `HashMap` be unsafe?**
`HashMap` is not built for threads. If two client threads `put` at the same time, an entry can be lost, or a resize can leave the table corrupted. If one thread loops over the map while another adds or removes, the loop throws `ConcurrentModificationException` or skips clients. One thread may also not see another thread's change at all, because nothing forces the memory to be shared. And even a thread-safe map wouldn't fix "check whether the name is free, then add it": two threads could both see the name as free and both take it. That's why the whole check-then-act sequence runs inside one `synchronized` method.

**7. How are unexpected client disconnections handled?**
On the server, when a client closes its window or the network drops, that client's `readLine()` returns `null` or throws. The handler's `finally` block always closes the socket, removes the client from the registry, logs the disconnection and pushes the new client list to the window. Other players are unaffected because their threads and sessions are separate. A bad message only gets an `ERROR` reply, and an unexpected exception while handling a request is caught and answered with `ERROR|SERVER_ERROR`, so one client can never take the server down.

On the client, when the server stops or the connection drops, the reader thread reports `onDisconnected` (after any `GOODBYE` reason). `MessageProcessor` marks the state as lost on the JavaFX thread: a red banner explains what happened, the connection pill turns red, every game button is disabled, and **Reconnect** or **Back to Connect** are offered. Events from an old connection are ignored after the player reconnects, so a late message from a dead socket can't affect the new session.

**8. How were the TestFX tests designed to avoid dependence on unpredictable network behavior?**
The client never creates its socket directly. `ClientApp.showClient(stage, factory)` takes a factory for the `ServerConnection` interface. The real app passes `SocketServerConnection::new`, and the tests pass a `FakeServerConnection`. The fake opens no socket. It records every line the client sends, and the test decides exactly which server lines "arrive" (`fake.serverSends("CARDS|KH,KS,4D|Pair")`), whether connecting fails (`failNextConnect`), and when the connection drops (`dropConnection()`). Because those events still go through `MessageProcessor` and `Platform.runLater`, the tests exercise the real threading path. `WaitForAsyncUtils.waitForFxEvents()` waits until the JavaFX thread has processed them, so there are no sleeps or timeouts. Every run sees the same messages in the same order.

## Tests

| File | Tests | What they cover |
|---|---|---|
| `client/ClientUiTest` | 14 (TestFX) | Start screen and How to Play panel (2), connection screen input (2), navigation between screens (3), betting controls and enabled/disabled states (3), server errors, failed connection, rejected name, lost connection and reconnect (4) |
| `server/GameSessionTest` | 8 | Bets, wrong-phase actions, payouts, fold, ante carry-over, separate sessions |
| `server/ClientRegistryTest` | 4 | Add/find/remove/count, unique names, 50 threads adding at once, 40 threads racing for one name |
| `protocol/ProtocolTest` | 4 | Parsing, bad input, message format, safe names and text |
| `logic/ThreeCardLogicTest`, `model/DeckDealerTest` | 44 | Hand ranks, payouts, deck and dealer (from Project 2) |

## AI assistance
Parts of this project's code and documentation were written with help from Claude (AI), as allowed by the course.
