package edu.uic.cs342.poker.server;

import org.junit.jupiter.api.Test;

import java.net.Socket;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientRegistryTest {
    private static final ServerEvents NO_EVENTS = new ServerEvents() {
        public void onLog(LogType type, String text) { }
        public void onClientsChanged(List<ClientInfo> clients) { }
        public void onServerStarted(int port) { }
        public void onServerStopped(String reason) { }
    };

    private static ClientHandler handler(int id, ClientRegistry r) {
        return new ClientHandler(id, new Socket(), r, NO_EVENTS);
    }

    @Test
    void addFindRemoveAndCount() {
        ClientRegistry r = new ClientRegistry();
        r.add(handler(101, r));
        r.add(handler(102, r));
        assertEquals(2, r.count());
        assertEquals(101, r.find(101).getClientId());
        r.remove(101);
        assertEquals(1, r.count());
        assertEquals(102, r.snapshot().get(0).id());
    }

    @Test
    void aNameCanOnlyBeClaimedOnce() {
        ClientRegistry r = new ClientRegistry();
        r.add(handler(101, r));
        r.add(handler(102, r));
        assertTrue(r.claimName(101, "Alex"));
        assertFalse(r.claimName(102, "alex"));
        assertTrue(r.claimName(102, "Bea"));
    }

    @Test
    void manyThreadsAddingAtOnceLoseNothing() throws Exception {
        ClientRegistry r = new ClientRegistry();
        int threads = 50;
        CountDownLatch go = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            int id = 1000 + t;
            new Thread(() -> {
                try {
                    go.await();
                    r.add(handler(id, r));
                    r.snapshot();          // reading while others write must not fail
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        go.countDown();
        done.await();
        assertEquals(threads, r.count());
    }

    @Test
    void onlyOneOfManyThreadsGetsTheSameName() throws Exception {
        ClientRegistry r = new ClientRegistry();
        int threads = 40;
        for (int t = 0; t < threads; t++) {
            r.add(handler(t, r));
        }
        AtomicInteger winners = new AtomicInteger();
        CountDownLatch go = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            int id = t;
            new Thread(() -> {
                try {
                    go.await();
                    if (r.claimName(id, "Alex")) {
                        winners.incrementAndGet();
                    }
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        go.countDown();
        done.await();
        assertEquals(1, winners.get());
    }
}
