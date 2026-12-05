package com.atlasassist.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.atlasassist.shared.security.TenantId;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AsteriskVoiceServerTest {

    @TempDir
    private Path audioDirectory;

    @Mock
    private DeepSeekSpeechClient speechClient;

    @Mock
    private VoiceConversationService conversationService;

    @Test
    void playsRecordsAndAnswersACompleteCall() throws Exception {
        int port = availablePort();
        when(speechClient.synthesize(anyString())).thenReturn(new byte[] {1, 2, 3});
        when(speechClient.transcribe(any(byte[].class))).thenReturn("yes");
        when(conversationService.handle(eq(TenantId.TENANT_A), anyString(), eq("yes")))
                .thenAnswer(invocation -> new VoiceConversationResponse(
                        invocation.getArgument(1),
                        "Support case created",
                        VoiceConversationStage.CASE_CREATED,
                        UUID.randomUUID(),
                        UUID.randomUUID()));
        AsteriskVoiceServer server = new AsteriskVoiceServer(
                new AsteriskProperties(true, port, TenantId.TENANT_A, audioDirectory.toString()),
                speechClient,
                conversationService);
        server.start();
        List<String> commands = new ArrayList<>();

        try (Socket socket = new Socket("localhost", port);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter writer = new BufferedWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            socket.setSoTimeout(10000);
            writer.write("agi_network: yes\n\n");
            writer.flush();
            String command;
            while ((command = reader.readLine()) != null) {
                commands.add(command);
                if (command.startsWith("RECORD FILE ")) {
                    String recording = command.split(" ")[2];
                    Files.write(Path.of(recording + ".wav"), new byte[] {4, 5, 6});
                }
                writer.write("200 result=0\n");
                writer.flush();
            }
        } finally {
            server.stop();
        }

        assertThat(commands).anyMatch(command -> command.startsWith("RECORD FILE "));
        assertThat(commands.stream().filter(command -> command.startsWith("EXEC PLAYBACK "))).hasSize(2);
        verify(speechClient).transcribe(any(byte[].class));
        verify(conversationService).handle(eq(TenantId.TENANT_A), anyString(), eq("yes"));
    }

    private static int availablePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException ex) {
            throw new IllegalStateException("No local port available for Asterisk test", ex);
        }
    }
}
