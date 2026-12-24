package com.jurassicpay;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lightweight anonymous read-only Twitch IRC client (no login or API key needed).
 * Automatically forwards incoming messages to GiveawayManager for !join <ign> entries.
 */
public final class StreamChatClient {
    private static StreamChatClient instance;
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final Random RNG = new Random();

    public record ChatMsg(String time, String badge, int badgeColor, String user, String text) {}

    public String platform = "Twitch"; // Twitch or YouTube
    public String channel = "indominrex";
    public volatile boolean connected = false;
    public volatile boolean connecting = false;
    public volatile String statusText = "Offline";
    public boolean overlayEnabled = false;
    public boolean showBadges = true;
    public boolean hideCommands = false;

    public final List<ChatMsg> messages = new CopyOnWriteArrayList<>();

    private Thread worker;
    private Socket socket;

    private StreamChatClient() {
        messages.add(new ChatMsg("16:40", "MOD", 0xFF4ADE80, "RexGuard", "Welcome! Type !join <ign> to enter!"));
        messages.add(new ChatMsg("16:41", "SUB", 0xFFFBBF24, "VelociFan99", "!join VelociFan99"));
        messages.add(new ChatMsg("16:42", "VIP", 0xFFC084FC, "AmberMC", "!join AmberMC"));
    }

    public static synchronized StreamChatClient get() {
        if (instance == null) {
            instance = new StreamChatClient();
        }
        return instance;
    }

    public void connect(String rawChannel) {
        disconnect();
        String ch = rawChannel == null ? "" : rawChannel.trim().toLowerCase().replaceAll("^[@#]", "");
        if (ch.isEmpty()) {
            statusText = "Enter channel name";
            return;
        }
        channel = ch;
        if (!"Twitch".equalsIgnoreCase(platform)) {
            statusText = "YouTube needs API bridge";
            addSystem("Use Test !join or switch to Twitch for live chat.");
            return;
        }

        connecting = true;
        statusText = "Connecting #" + ch + "...";
        worker = new Thread(() -> {
            try (Socket s = new Socket("irc.chat.twitch.tv", 6667)) {
                this.socket = s;
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));

                out.write("CAP REQ :twitch.tv/tags\r\n");
                out.write("PASS SCHMOOPIIE\r\n");
                out.write("NICK justinfan" + (10000 + RNG.nextInt(89999)) + "\r\n");
                out.write("JOIN #" + ch + "\r\n");
                out.flush();

                connected = true;
                connecting = false;
                statusText = "Live #" + ch;
                addSystem("Connected to Twitch #" + ch);

                String line;
                while (connected && (line = in.readLine()) != null) {
                    if (line.startsWith("PING")) {
                        out.write("PONG :tmi.twitch.tv\r\n");
                        out.flush();
                        continue;
                    }
                    if (line.contains("PRIVMSG #")) {
                        parsePrivMsg(line);
                    }
                }
            } catch (Exception e) {
                if (connecting || connected) {
                    statusText = "Disconnected";
                }
            } finally {
                connected = false;
                connecting = false;
            }
        }, "indospark-twitch-irc");
        worker.setDaemon(true);
        worker.start();
    }

    public void disconnect() {
        connected = false;
        connecting = false;
        statusText = "Offline";
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {}
        socket = null;
    }

    private void parsePrivMsg(String raw) {
        try {
            String badge = "";
            int badgeCol = 0xFF38BDF8;
            String rest = raw;
            if (raw.startsWith("@")) {
                int sp = raw.indexOf(' ');
                if (sp > 0) {
                    String tags = raw.substring(1, sp);
                    rest = raw.substring(sp + 1);
                    if (tags.contains("moderator/1") || tags.contains("broadcaster/1")) {
                        badge = "MOD"; badgeCol = 0xFF4ADE80;
                    } else if (tags.contains("subscriber/1")) {
                        badge = "SUB"; badgeCol = 0xFFFBBF24;
                    } else if (tags.contains("vip/1")) {
                        badge = "VIP"; badgeCol = 0xFFC084FC;
                    }
                }
            }
            int bang = rest.indexOf('!');
            int msgIdx = rest.indexOf(" :", rest.indexOf("PRIVMSG"));
            if (bang <= 1 || msgIdx < 0) return;
            String user = rest.substring(1, bang);
            String text = rest.substring(msgIdx + 2).trim();

            GiveawayManager.get().onChatMessage(user, text);
            if (hideCommands && text.startsWith("!")) return;
            addMessage(badge, badgeCol, user, text);
        } catch (Exception ignored) {}
    }

    public void addTestJoin() {
        String[] sample = {"RexHunter", "BlueRaptor", "TrikeBoss", "MosaKing", "PteroFly", "AmberWolf"};
        String ign = sample[RNG.nextInt(sample.length)] + (10 + RNG.nextInt(89));
        String txt = GiveawayManager.get().joinWord + " " + ign;
        addMessage("SUB", 0xFFFBBF24, ign, txt);
        GiveawayManager.get().addEntrant(ign);
    }

    public void addSystem(String text) {
        addMessage("", 0xFF38BDF8, "SYSTEM", text);
    }

    public void addMessage(String badge, int badgeCol, String user, String text) {
        messages.add(new ChatMsg(LocalTime.now().format(HM), badge, badgeCol, user, text));
        while (messages.size() > 35) messages.remove(0);
    }

    public void removeMessage(int index) {
        if (index >= 0 && index < messages.size()) {
            messages.remove(index);
        }
    }
}
