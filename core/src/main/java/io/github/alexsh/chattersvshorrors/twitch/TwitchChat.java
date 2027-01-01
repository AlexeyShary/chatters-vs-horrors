package io.github.alexsh.chattersvshorrors.twitch;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class TwitchChat implements AutoCloseable {
    public enum State { OFF, CONNECTING, LIVE, RETRY, REJECTED }
    private static final URI ENDPOINT = URI.create("wss://irc-ws.chat.twitch.tv:443");
    @FunctionalInterface interface Connector {
        CompletableFuture<WebSocket> open(HttpClient client,WebSocket.Listener listener);
    }
    private final Connector connector;
    private final Consumer<Irc.Input> sink;
    private final Runnable clear;
    private Thread worker;
    private volatile State state = State.OFF;

    public TwitchChat(Consumer<Irc.Input> sink,Runnable clear) {
        this(sink,clear,(client,listener) -> client.newWebSocketBuilder()
            .connectTimeout(Duration.ofSeconds(12)).buildAsync(ENDPOINT,listener));
    }

    TwitchChat(Consumer<Irc.Input> sink,Runnable clear,Connector connector) {
        this.connector = connector;
        this.sink = sink;
        this.clear = clear;
    }

    public State state() { return state; }

    public synchronized void connect(String value) {
        String channel = Irc.channel(value);
        close();
        state = State.CONNECTING;
        worker = Thread.ofVirtual().name("twitch-irc").unstarted(() -> run(channel));
        worker.start();
    }

    @Override public synchronized void close() {
        if (worker!=null) worker.interrupt();
        worker = null;
        state = State.OFF;
        clear.run();
    }

    private synchronized void update(State next) {
        if (Thread.currentThread()==worker) state = next;
    }

    private synchronized void deliver(Irc.Input input) {
        if (Thread.currentThread()==worker) sink.accept(input);
    }

    private void run(String channel) {
        var parser = new Irc();
        int delay = 1;
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    session(client,channel,parser);
                    update(State.REJECTED);
                    return;
                } catch (IOException | ExecutionException | RuntimeException e) {
                    if (state==State.LIVE) delay = 1;
                    update(State.RETRY);
                    System.err.println("Twitch disconnected ("+e.getClass().getSimpleName()+"), retry in "+delay+"s");
                    Thread.sleep(delay*1000L);
                    delay = Math.min(60,delay*2);
                    update(State.CONNECTING);
                }
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }

    private static void send(WebSocket socket,String command) throws InterruptedException,ExecutionException {
        socket.sendText(command+"\r\n",true).orTimeout(10,TimeUnit.SECONDS).get();
    }

    private void session(HttpClient client,String channel,Irc parser)
            throws InterruptedException,ExecutionException,IOException {
        var listener = new Frames();
        var opening = connector.open(client,listener);
        WebSocket socket;
        try {
            socket = opening.get();
        } catch (InterruptedException stop) {
            opening.thenAccept(WebSocket::abort);
            throw stop;
        }
        try {
            send(socket,"CAP REQ :twitch.tv/tags twitch.tv/commands");
            send(socket,"NICK justinfan"+ThreadLocalRandom.current().nextInt(100000,100000000));
            send(socket,"JOIN #"+channel);
            long deadline = System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
            boolean live = false;
            while (!Thread.currentThread().isInterrupted()) {
                String frame = listener.queue.poll(live ? TimeUnit.MINUTES.toNanos(7) : deadline-System.nanoTime(),
                    TimeUnit.NANOSECONDS);
                if (frame==null || frame.isEmpty()) throw new IOException("IRC closed or timed out");
                for (String line : frame.split("\\r?\\n")) {
                    if (line.startsWith("PING ")) {
                        send(socket,"PONG "+line.substring(5));
                        continue;
                    }
                    String command = line.startsWith("@") ? line.substring(line.indexOf(' ')+1) : line;
                    if (command.equals("RECONNECT") || command.startsWith(":tmi.twitch.tv RECONNECT")) throw new IOException("IRC reconnect");
                    if (command.startsWith(":tmi.twitch.tv NOTICE ") || command.startsWith(":tmi.twitch.tv 403 "))
                        return;
                    if (command.equals(":tmi.twitch.tv ROOMSTATE #"+channel)) {
                        live = true;
                        update(State.LIVE);
                    }
                    if (live) parser.parse(channel,line).ifPresent(this::deliver);
                }
                socket.request(1);
            }
            throw new InterruptedException();
        } finally {
            socket.abort();
        }
    }

    private static final class Frames implements WebSocket.Listener {
        final BlockingQueue<String> queue = new ArrayBlockingQueue<>(2);
        final StringBuilder buffer = new StringBuilder();

        @Override public CompletionStage<?> onText(WebSocket ws,CharSequence part,boolean last) {
            if (buffer.length()+part.length()>65536) {
                ws.abort();
                queue.offer("");
            } else if (last) {
                queue.offer(buffer.append(part).toString());
                buffer.setLength(0);
            } else {
                buffer.append(part);
                ws.request(1);
            }
            return null;
        }

        @Override public CompletionStage<?> onClose(WebSocket ws,int status,String reason) {
            queue.offer("");
            return null;
        }

        @Override public void onError(WebSocket ws,Throwable error) { queue.offer(""); }
    }
}
