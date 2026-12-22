package ua.com.merchik.merchik.websocket;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import io.reactivex.rxjava3.schedulers.TestScheduler;
import okhttp3.Request;
import okhttp3.WebSocket;
import okio.ByteString;
import ua.com.merchik.merchik.data.WebSocketData.WebSocketData;
import ua.com.merchik.merchik.websocket.WebSocketManager.Session;

import static org.junit.Assert.*;

public class WebSocketManagerTest implements WebSocketManager.Host {
    private static final String ACK = "{\"state\":true,\"mod\":\"auth\"}";
    private static final String CHAT = "{\"action\":\"chat_message\",\"chat\":{\"msg_id\":5}}";
    private final TestScheduler time = new TestScheduler();
    private final List<Socket> connections = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final List<String> logs = new ArrayList<>();
    private final WebSocketManager manager = new WebSocketManager(this, (request, listener) -> {
        Socket socket = new Socket(request);
        connections.add(socket);
        return socket;
    }, time);
    private Session session = new Session(11, "first", "token-a");
    private int checks;
    private int syncs;
    private int dismissals;
    private BooleanSupplier valid;
    private Consumer<Boolean> completion;
    private boolean deferCheck;

    @Override public Session currentSession() { return session; }

    @Override public void checkSession(BooleanSupplier current, Consumer<Boolean> done) {
        checks++;
        valid = current;
        completion = done;
        if (!deferCheck) done.accept(true);
    }

    @Override public void syncChats() { syncs++; }

    @Override public void dismissProgress() { dismissals++; }

    @Override public void deliver(WebSocketData event, String sessionId) {
        events.add(sessionId + ":" + event.action);
    }

    @Override public void log(String event) {
        assertFalse(event.contains("token-a"));
        assertFalse(event.contains("first"));
        logs.add(event);
    }

    private void start() {
        manager.setForeground(true);
        manager.setOnline(true);
    }

    private Socket open() {
        Socket socket = connections.get(connections.size() - 1);
        manager.onOpen(socket, null);
        time.triggerActions();
        return socket;
    }

    private void receive(Socket socket, String message) {
        manager.onMessage(socket, message);
        time.triggerActions();
    }

    private void seconds(int count) {
        time.advanceTimeBy(count, TimeUnit.SECONDS);
    }

    @Test public void invalidEventLogsShapeAndCauseWithoutInterruptingDelivery() {
        start();
        Socket socket = open();
        receive(socket, ACK);
        receive(socket, "{\"mod\":\"chat\",\"action\":\"chat_read\",\"type\":\"receipt\","
                + "\"chat\":[{\"msg_id\":123456,\"msg\":\"private text\",\"dt_read\":null}],"
                + "\"state\":true,\"token\":\"token-a\",\"session_id\":\"first\"}");
        String log = logs.get(logs.size() - 1);
        assertTrue(log, log.startsWith("invalid frame: JsonSyntaxException"));
        assertTrue(log, log.contains("mod=chat action=chat_read type=receipt"));
        assertTrue(log, log.contains("Expected BEGIN_OBJECT but was BEGIN_ARRAY"));
        assertTrue(log, log.contains("$.chat"));
        assertTrue(log, log.contains("chat:[{msg_id:NUMBER,msg:STRING,dt_read:NULL}],state:BOOLEAN"));
        assertFalse(log, log.contains("123456"));
        assertFalse(log, log.contains("private text"));
        assertTrue(manager.isAuthenticated());
        receive(socket, CHAT);
        assertEquals(List.of("first:chat_message"), events);
        assertEquals(1, connections.size());
        assertEquals(1, syncs);
    }

    @Test public void incompleteJsonLogsAvailableFieldsAndParserLocation() {
        start();
        Socket socket = open();
        receive(socket, "{\"action\":\"chat_message\",\"chat\":{\"msg\":\"private text\",\"msg_id\":");
        String log = logs.get(logs.size() - 1);
        assertTrue(log, log.contains("action=chat_message"));
        assertTrue(log, log.contains("line 1 column"));
        assertTrue(log, log.contains("chat:{msg:STRING,msg_id:<invalid>"));
        assertFalse(log, log.contains("private text"));
    }

    @Test public void invalidNumbersAndLargePayloadsDoNotLeakIntoLogs() {
        start();
        Socket socket = open();
        receive(socket, "{\"action\":\"chat_message\",\"chat\":{\"msg_id\":\"token-a\"},"
                + "\"items\":[" + "1,".repeat(2000) + "2]}");
        String log = logs.get(logs.size() - 1);
        assertTrue(log, log.contains("NumberFormatException"));
        assertTrue(log, log.contains("items:[NUMBER,NUMBER,NUMBER,...]"));
        assertTrue(log, log.length() < 500);
        assertFalse(log.contains("\n"));
    }

    @Test public void onlyPositiveAuthFromCurrentSocketEnablesDeliveryAndSuppressesPush() {
        start();
        assertFalse(manager.isAuthenticated());
        Socket socket = open();
        assertTrue(socket.sent.endsWith("\u0001"));
        JsonObject auth = JsonParser.parseString(socket.sent.substring(0, socket.sent.length() - 1)).getAsJsonObject();
        assertEquals("auth", auth.get("act").getAsString());
        assertEquals("auth", auth.get("mod").getAsString());
        assertEquals(11, auth.get("user_id").getAsInt());
        assertEquals("token-a", auth.get("token").getAsString());
        assertEquals(5, auth.getAsJsonObject("selector").get("platform_id").getAsInt());
        assertEquals("first", auth.getAsJsonObject("selector").get("session_id").getAsString());
        receive(socket, "broken");
        receive(socket, "{\"state\":true,\"mod\":\"other\"}");
        receive(socket, CHAT);
        assertFalse(manager.isAuthenticated());
        assertTrue(events.isEmpty());
        receive(socket, ACK);
        receive(socket, ACK);
        receive(socket, CHAT);
        receive(socket, "{\"action\":\"global_notice\"}");
        manager.setForeground(true);
        manager.ensureConnected();
        seconds(100);
        assertTrue(manager.isAuthenticated());
        assertEquals(1, checks);
        assertEquals(1, syncs);
        assertEquals(List.of("first:chat_message", "first:global_notice"), events);
    }

    @Test public void rejectedOrUnconfirmedAuthNeverActivatesTheSocket() {
        start();
        for (String invalid : new String[]{"false", "null", "\"true\""}) {
            Socket socket = open();
            receive(socket, "{\"mod\":\"auth\",\"state\":" + invalid + "}");
            assertTrue(socket.cancelled);
            assertFalse(manager.isAuthenticated());
            seconds(30);
        }
        Socket socket = open();
        seconds(9);
        assertFalse(socket.cancelled);
        seconds(1);
        assertTrue(socket.cancelled);
        receive(socket, ACK);
        assertFalse(manager.isAuthenticated());
        assertEquals(0, syncs);
    }

    @Test public void retryBackoffSurvivesCronTicksAndDoubleDisconnectAndResetsAfterAuth() {
        start();
        for (int delay : new int[]{5, 10, 20, 30, 60, 60}) {
            Socket socket = open();
            int attempts = checks;
            manager.onFailure(socket, new IOException(), null);
            manager.onClosed(socket, 1000, "");
            time.triggerActions();
            seconds(delay - 1);
            manager.ensureConnected();
            manager.setForeground(true);
            assertEquals(attempts, checks);
            seconds(1);
            assertEquals(attempts + 1, checks);
        }
        Socket socket = open();
        receive(socket, ACK);
        manager.onClosing(socket, 1001, "");
        assertFalse(manager.isAuthenticated()); // FCM need not wait for the main thread.
        time.triggerActions();
        assertFalse(manager.isAuthenticated());
        int attempts = checks;
        seconds(5);
        assertEquals(attempts + 1, checks);
        receive(open(), ACK);
        assertEquals(2, syncs);
    }

    @Test public void networkAndForegroundRestorationReconnectWithoutWaitingOrStartingDuplicates() {
        start();
        Socket old = open();
        receive(old, ACK);
        manager.setOnline(false);
        assertTrue(old.cancelled);
        assertFalse(manager.isAuthenticated());
        seconds(300);
        assertEquals(1, checks);
        manager.setOnline(true);
        manager.setOnline(true);
        assertEquals(2, checks);
        Socket current = open();
        receive(current, ACK);
        manager.onFailure(old, new IOException(), null);
        assertTrue(manager.isAuthenticated());
        time.triggerActions();
        assertTrue(manager.isAuthenticated());
        manager.setForeground(false);
        assertTrue(current.cancelled);
        manager.setOnline(false);
        manager.setOnline(true);
        seconds(300);
        assertEquals(2, checks);
        manager.setForeground(true);
        assertEquals(3, checks);
        receive(open(), ACK);
        assertEquals(3, syncs);
    }

    @Test public void accountChangeInvalidatesFramesAndLogoutStopsRetries() {
        start();
        Socket old = open();
        receive(old, ACK);
        session = new Session(22, "second", "token-b");
        assertFalse(manager.isAuthenticated());
        manager.ensureConnected();
        assertTrue(old.cancelled);
        Socket current = open();
        receive(old, ACK);
        assertFalse(manager.isAuthenticated());
        receive(current, ACK);
        receive(old, CHAT);
        receive(current, CHAT);
        assertEquals(List.of("second:chat_message"), events);
        session = null;
        manager.ensureConnected();
        assertTrue(current.cancelled);
        seconds(180);
        assertEquals(2, checks);
    }

    @Test public void sameWifiComingBackInterruptsOnlyTheRetryDelay() {
        start();
        Socket old = open();
        receive(old, ACK);
        manager.onFailure(old, new IOException(), null);
        assertFalse(manager.isAuthenticated());
        time.triggerActions();
        assertEquals(1, dismissals);
        manager.onNetworkValidated();
        manager.onNetworkValidated();
        assertEquals(2, checks);
        receive(open(), ACK);
        seconds(60);
        assertEquals(2, checks);
        assertEquals(2, syncs);
        assertEquals(1, dismissals);
    }

    @Test public void noSessionOrMissingTokenCannotOpenSocket() {
        session = null;
        start();
        assertEquals(0, checks);
        session = new Session(11, "first", null);
        manager.ensureConnected();
        assertTrue(connections.isEmpty());
        assertFalse(manager.isAuthenticated());
        session = new Session(11, "first", "token-a");
        seconds(5);
        assertEquals(1, connections.size());
    }

    @Test public void staleSessionCheckCannotLogInOrCreateSocketForAnotherUser() {
        deferCheck = true;
        start();
        Consumer<Boolean> old = completion;
        BooleanSupplier before = valid;
        session = new Session(22, "second", "token-b");
        assertFalse(before.getAsBoolean());
        manager.ensureConnected();
        assertEquals(2, checks);
        old.accept(true);
        assertTrue(connections.isEmpty());
        assertTrue(valid.getAsBoolean());
        session = new Session(22, "refresh", "token-c");
        completion.accept(true);
        manager.ensureConnected();
        assertEquals(1, connections.size());
        assertTrue(open().sent.contains("refresh"));
    }

    @Test public void stalledSessionAndHandshakeAreBoundedAndRetryIsCancelledInBackground() {
        deferCheck = true;
        start();
        BooleanSupplier pending = valid;
        seconds(90);
        assertFalse(pending.getAsBoolean());
        deferCheck = false;
        seconds(5);
        assertEquals(1, connections.size());
        seconds(30);
        assertTrue(connections.get(0).cancelled);
        manager.setForeground(false);
        seconds(300);
        assertEquals(2, checks);
    }

    private static final class Socket implements WebSocket {
        private final Request request;
        private String sent;
        private boolean cancelled;

        Socket(Request request) { this.request = request; }
        @Override public Request request() { return request; }
        @Override public long queueSize() { return 0; }
        @Override public boolean send(String text) { sent = text; return true; }
        @Override public boolean send(ByteString bytes) { throw new AssertionError(); }
        @Override public boolean close(int code, String reason) { return true; }
        @Override public void cancel() { cancelled = true; }
    }
}
