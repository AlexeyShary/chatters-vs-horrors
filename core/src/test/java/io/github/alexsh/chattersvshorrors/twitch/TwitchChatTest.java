package io.github.alexsh.chattersvshorrors.twitch;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TwitchChatTest {
    private static final class Fake implements WebSocket {
        final BlockingQueue<String> sent = new LinkedBlockingQueue<>();
        final WebSocket.Listener listener;
        volatile boolean aborted;
        Fake(WebSocket.Listener listener) { this.listener = listener; }

        void join(String channel) throws Exception {
            assertEquals("CAP REQ :twitch.tv/tags twitch.tv/commands\r\n",sent.poll(3,TimeUnit.SECONDS));
            assertTrue(sent.poll(3,TimeUnit.SECONDS).matches("NICK justinfan[0-9]+\\r\\n"));
            assertEquals("JOIN #"+channel+"\r\n",sent.poll(3,TimeUnit.SECONDS));
            listener.onText(this,"@room-id=42 :tmi.twitch.tv ROOMSTATE #"+channel+"\r\n",true);
        }

        void message(String channel,int id) {
            listener.onText(this,"@id="+id+";display-name=Test"+id+" :test!a@b PRIVMSG #"+channel+" :!cvh_join\r\n",true);
        }

        public CompletableFuture<WebSocket> sendText(CharSequence text,boolean last) {
            sent.add(text.toString());
            return CompletableFuture.completedFuture(this);
        }
        public void request(long n) {}
        public void abort() { aborted = true; }
        public boolean isInputClosed() { return aborted; }
        public boolean isOutputClosed() { return aborted; }
        public String getSubprotocol() { return ""; }
        public CompletableFuture<WebSocket> sendBinary(ByteBuffer b,boolean last) { throw new AssertionError(); }
        public CompletableFuture<WebSocket> sendPing(ByteBuffer b) { throw new AssertionError(); }
        public CompletableFuture<WebSocket> sendPong(ByteBuffer b) { throw new AssertionError(); }
        public CompletableFuture<WebSocket> sendClose(int code,String reason) { throw new AssertionError(); }
    }

    @Test void reconnectDeduplicationPingAndSwitch() throws Exception {
        var sockets = new LinkedBlockingQueue<Fake>();
        var players = new LinkedBlockingQueue<String>();
        try (var chat = new TwitchChat(input -> players.add(input.name()),players::clear,(client,listener) -> {
            var ws = new Fake(listener);
            sockets.add(ws);
            return CompletableFuture.completedFuture(ws);
        })) {
            chat.connect("first");
            var first = sockets.poll(5,TimeUnit.SECONDS);
            first.join("first");
            first.message("first",1);
            assertEquals("Test1",players.poll(3,TimeUnit.SECONDS));
            first.listener.onClose(first,1001,"lost");
            var second = sockets.poll(5,TimeUnit.SECONDS);
            second.join("first");
            second.listener.onText(second,"PING :tmi.",false);
            second.listener.onText(second,"twitch.tv\r\n",true);
            assertEquals("PONG :tmi.twitch.tv\r\n",second.sent.poll(3,TimeUnit.SECONDS));
            second.message("first",1);
            second.message("first",2);
            assertEquals("Test2",players.poll(3,TimeUnit.SECONDS));
            assertEquals(TwitchChat.State.LIVE,chat.state());
            chat.connect("other");
            second.message("first",3);
            var third = sockets.poll(5,TimeUnit.SECONDS);
            third.join("other");
            third.message("other",4);
            assertEquals("Test4",players.poll(3,TimeUnit.SECONDS));
        }
    }
}
