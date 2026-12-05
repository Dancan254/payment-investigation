package com.atlasassist.voice;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
@ConditionalOnProperty(name = "app.voice.asterisk.enabled", havingValue = "true")
class AsteriskVoiceServer {

    private static final Logger log = LoggerFactory.getLogger(AsteriskVoiceServer.class);
    private static final int MAX_TURNS = 10;

    private final AsteriskProperties properties;
    private final DeepSeekSpeechClient speechClient;
    private final VoiceConversationService conversationService;
    private final ExecutorService executor = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "asterisk-voice");
        thread.setDaemon(true);
        return thread;
    });
    private ServerSocket serverSocket;

    AsteriskVoiceServer(
            AsteriskProperties properties,
            DeepSeekSpeechClient speechClient,
            VoiceConversationService conversationService) {
        this.properties = properties;
        this.speechClient = speechClient;
        this.conversationService = conversationService;
    }

    @PostConstruct
    void start() throws IOException {
        Files.createDirectories(Path.of(properties.audioDirectory()));
        serverSocket = new ServerSocket(properties.port());
        executor.execute(this::acceptCalls);
        log.info("Asterisk FastAGI listening on port {}", properties.port());
    }

    @PreDestroy
    void stop() throws IOException {
        if (serverSocket != null) {
            serverSocket.close();
        }
        executor.shutdownNow();
    }

    private void acceptCalls() {
        while (!serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                executor.execute(() -> handleCall(socket));
            } catch (SocketException ex) {
                if (!serverSocket.isClosed()) {
                    log.warn("Asterisk FastAGI socket failed");
                }
            } catch (IOException ex) {
                log.warn("Could not accept Asterisk call");
            }
        }
    }

    private void handleCall(Socket socket) {
        try (socket;
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter writer = new BufferedWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            socket.setSoTimeout(120000);
            readAgiHeaders(reader);
            runConversation(new AgiConnection(reader, writer));
        } catch (Exception ex) {
            log.warn("Asterisk voice call ended after a transport or speech failure");
        }
    }

    private static void readAgiHeaders(BufferedReader reader) throws IOException {
        String header;
        while ((header = reader.readLine()) != null && !header.isEmpty()) {
        }
    }

    private void runConversation(AgiConnection agi) throws IOException {
        String conversationId = UUID.randomUUID().toString();
        speak(agi, conversationId, "welcome", "Welcome to Atlas Assist. "
                + "Please provide your account number and payment reference.");

        for (int turn = 0; turn < MAX_TURNS; turn++) {
            String transcript = transcribeCaller(agi, conversationId, turn);
            if (transcript == null) {
                speak(agi, conversationId, "speech-retry-" + turn,
                        "Speech recognition is temporarily unavailable. Please try again.");
                continue;
            }
            if (transcript.isBlank()) {
                speak(agi, conversationId, "retry-" + turn,
                        "I did not catch that. Please repeat the account number and payment reference.");
                continue;
            }

            VoiceConversationResponse response = conversationService.handle(
                    properties.tenantId(), conversationId, transcript);
            speak(agi, conversationId, "reply-" + turn, response.reply());
            if (response.stage() == VoiceConversationStage.CASE_CREATED) {
                return;
            }
        }
    }

    private String transcribeCaller(AgiConnection agi, String conversationId, int turn) {
        String recording = Path.of(properties.audioDirectory(), conversationId + "-" + turn).toString();
        Path wavFile = Path.of(recording + ".wav");
        try {
            agi.execute("RECORD FILE " + recording + " wav \"#\" 12000 s=2");
            return speechClient.transcribe(Files.readAllBytes(wavFile));
        } catch (IOException | RestClientException ex) {
            return null;
        } finally {
            try {
                Files.deleteIfExists(wavFile);
            } catch (IOException ex) {
                log.debug("Could not delete temporary caller recording");
            }
        }
    }

    private void speak(AgiConnection agi, String conversationId, String turn, String text) throws IOException {
        Path audio = Path.of(properties.audioDirectory(), conversationId + "-" + turn + "-reply.sln24");
        try {
            Files.write(audio, speechClient.synthesize(text));
            agi.execute("EXEC PLAYBACK " + audio.toString().replaceFirst("\\.sln24$", ""));
        } finally {
            Files.deleteIfExists(audio);
        }
    }

    private static final class AgiConnection {
        private final BufferedReader reader;
        private final BufferedWriter writer;

        private AgiConnection(BufferedReader reader, BufferedWriter writer) {
            this.reader = reader;
            this.writer = writer;
        }

        private String execute(String command) throws IOException {
            writer.write(command + "\n");
            writer.flush();
            String response = reader.readLine();
            if (response == null || !response.startsWith("200")) {
                throw new IOException("Asterisk rejected AGI command");
            }
            return response;
        }
    }
}
