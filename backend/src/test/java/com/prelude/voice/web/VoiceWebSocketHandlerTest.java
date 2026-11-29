package com.prelude.voice.web;

import com.prelude.identity.api.SessionValidity;
import com.prelude.interview.application.port.InterviewSessionGuard;
import com.prelude.voice.application.VoiceInterviewTurnService;
import com.prelude.voice.application.VoiceTurnEventSink;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.nio.ByteBuffer;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VoiceWebSocketHandlerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final VoiceInterviewTurnService turnService = mock(VoiceInterviewTurnService.class);
    private final InterviewSessionGuard interviewSessionGuard = mock(InterviewSessionGuard.class);
    private final SessionValidity sessionValidity = mock(SessionValidity.class);
    private final VoiceWebSocketHandler handler = new VoiceWebSocketHandler(
        objectMapper, turnService, interviewSessionGuard, sessionValidity);

    @Test
    void aRevokedSessionClosesTheSocketWithAPolicyStatusInsteadOfProcessingFrames() throws Exception {
        when(sessionValidity.isActive(eq("auth-session-1"), eq(7L))).thenReturn(false);
        WebSocketSession socket = socket();

        text(socket, Map.of("type", "start", "sessionId", 51));

        verify(socket).close(CloseStatus.POLICY_VIOLATION.withReason("session revoked"));
        verify(turnService, never()).transcribe(any(), any(), any(), any());
    }

    @Test
    void anActiveSessionIsAcceptedWithoutClosingTheSocketOrReportingAnError() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        when(interviewSessionGuard.isOngoing(7L, 51L)).thenReturn(true);

        text(socket, Map.of("type", "start", "sessionId", 51));

        verify(socket, never()).close(any(CloseStatus.class));
        verify(socket, never()).sendMessage(any());
    }

    @Test
    void aSessionThatIsNoLongerOngoingIsRefusedWithAnErrorFrame() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);

        text(socket, Map.of("type", "start", "sessionId", 51));

        verify(socket).sendMessage(any());
        verify(socket, never()).close(any(CloseStatus.class));
    }

    @Test
    void processingRejectsANewStartAndTheOldGenerationCannotWriteIntoTheNextSession() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        when(interviewSessionGuard.isOngoing(7L, 52L)).thenReturn(true);
        VoiceTurnEventSink oldSink = beginTranscription(socket);

        oldSink.assistantText("old");
        verify(socket, times(1)).sendMessage(any());
        text(socket, Map.of("type", "start", "sessionId", 52));
        verify(socket, times(2)).sendMessage(any());
        verify(interviewSessionGuard, never()).isOngoing(7L, 52L);

        oldSink.transcriptReady("确认后的回答");
        text(socket, Map.of("type", "start", "sessionId", 52));
        oldSink.assistantText("stale");
        oldSink.audio("stale");
        verify(socket, times(4)).sendMessage(any());
        verify(interviewSessionGuard).isOngoing(7L, 52L);

        handler.handleBinaryMessage(socket, new BinaryMessage(ByteBuffer.wrap(new byte[] {2})));
        text(socket, Map.of("type", "stop"));
        verify(turnService).transcribe(eq(7L), eq(52L), any(), any());
        verify(turnService, times(1)).transcribe(eq(7L), eq(51L), any(), any());
    }

    @Test
    void aLateCallbackCannotWriteIntoTheNextTurnOfTheSameSession() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        VoiceTurnEventSink previous = beginTranscription(socket);
        previous.transcriptReady("确认后的回答");

        text(socket, Map.of("type", "start", "sessionId", 51));
        handler.handleBinaryMessage(socket, new BinaryMessage(ByteBuffer.wrap(new byte[] {2})));
        text(socket, Map.of("type", "stop"));
        ArgumentCaptor<VoiceTurnEventSink> sinks = ArgumentCaptor.forClass(VoiceTurnEventSink.class);
        verify(turnService, times(2)).transcribe(eq(7L), eq(51L), any(), sinks.capture());
        VoiceTurnEventSink current = sinks.getAllValues().getLast();
        clearInvocations(socket);

        previous.assistantText("late");
        verify(socket, never()).sendMessage(any());
        current.assistantText("current");
        verify(socket).sendMessage(any());
    }

    @Test
    void confirmedTranscriptStartsTheAnswerOnlyAfterSubmit() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        VoiceTurnEventSink transcriptSink = beginTranscription(socket);
        transcriptSink.transcriptReady("确认后的回答");

        text(socket, Map.of("type", "submit", "text", "确认后的回答"));

        verify(turnService).processConfirmedAnswer(eq(7L), eq(51L), eq("确认后的回答"), any());
    }

    @Test
    void mapsAcceptedAnswerAndCompletionToDistinctFrames() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        VoiceTurnEventSink transcriptSink = beginTranscription(socket);
        transcriptSink.transcriptReady("回答");
        text(socket, Map.of("type", "submit", "text", "回答"));
        ArgumentCaptor<VoiceTurnEventSink> answerSinks = ArgumentCaptor.forClass(VoiceTurnEventSink.class);
        verify(turnService).processConfirmedAnswer(eq(7L), eq(51L), eq("回答"), answerSinks.capture());

        answerSinks.getValue().userAccepted(12L, "回答");
        answerSinks.getValue().turnFinished();

        ArgumentCaptor<TextMessage> messages = ArgumentCaptor.forClass(TextMessage.class);
        verify(socket, times(4)).sendMessage(messages.capture());
        var accepted = objectMapper.readValue(messages.getAllValues().get(2).getPayload(), Map.class);
        var completed = objectMapper.readValue(messages.getAllValues().get(3).getPayload(), Map.class);
        assertThat(accepted).containsEntry("type", "user_accepted").containsEntry("id", 12);
        assertThat(completed).containsEntry("type", "status").containsEntry("status", "speech_end");
    }

    @Test
    void submitWithoutAConfirmedTranscriptIsRejected() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);

        text(socket, Map.of("type", "submit", "text", "回答"));

        verify(turnService, never()).processConfirmedAnswer(any(), any(), any(), any());
        verify(socket).sendMessage(any());
    }

    @Test
    void blankConfirmedTranscriptIsRejected() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        VoiceTurnEventSink transcriptSink = beginTranscription(socket);
        transcriptSink.transcriptReady("确认后的回答");

        text(socket, Map.of("type", "submit", "text", " "));

        verify(turnService, never()).processConfirmedAnswer(any(), any(), any(), any());
        verify(socket, times(3)).sendMessage(any());
    }

    @Test
    void answersLongerThanTheTextContractAreRejected() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        VoiceTurnEventSink transcriptSink = beginTranscription(socket);
        transcriptSink.transcriptReady("确认后的回答");

        text(socket, Map.of("type", "submit", "text", "答".repeat(4001)));

        verify(turnService, never()).processConfirmedAnswer(any(), any(), any(), any());
        verify(socket, times(3)).sendMessage(any());
    }

    @Test
    void recoverableErrorsAreMarkedNonTerminalOnTheWire() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        VoiceTurnEventSink sink = beginTranscription(socket);

        sink.error("语音合成失败，继续以文字显示", false);

        ArgumentCaptor<TextMessage> messages = ArgumentCaptor.forClass(TextMessage.class);
        verify(socket).sendMessage(messages.capture());
        var payload = objectMapper.readValue(messages.getValue().getPayload(), Map.class);
        assertThat(payload).containsEntry("terminal", false);
    }

    @Test
    void revocationDuringProcessingClosesTheConnection() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        VoiceTurnEventSink sink = beginTranscription(socket);
        when(sessionValidity.isActive(eq("auth-session-1"), eq(7L))).thenReturn(false);

        assertThat(sink.isCurrent()).isFalse();

        verify(socket).close(CloseStatus.POLICY_VIOLATION.withReason("session revoked"));
    }

    @Test
    void closingTheConnectionInvalidatesEverySinkGeneration() throws Exception {
        activeSocket();
        WebSocketSession socket = socket();
        handler.afterConnectionEstablished(socket);
        VoiceTurnEventSink sink = beginTranscription(socket);

        handler.afterConnectionClosed(socket, CloseStatus.NORMAL);
        sink.status("speech_end");
        sink.error("late");

        verify(socket, never()).sendMessage(any());
        assertThat(sink.isCurrent()).isFalse();
    }

    private VoiceTurnEventSink beginTranscription(WebSocketSession socket) throws Exception {
        when(interviewSessionGuard.isOngoing(7L, 51L)).thenReturn(true);
        text(socket, Map.of("type", "start", "sessionId", 51));
        handler.handleBinaryMessage(socket, new BinaryMessage(ByteBuffer.wrap(new byte[] {1})));
        text(socket, Map.of("type", "stop"));
        ArgumentCaptor<VoiceTurnEventSink> sinks = ArgumentCaptor.forClass(VoiceTurnEventSink.class);
        verify(turnService).transcribe(eq(7L), eq(51L), any(), sinks.capture());
        return sinks.getValue();
    }

    private void activeSocket() {
        when(sessionValidity.isActive(eq("auth-session-1"), eq(7L))).thenReturn(true);
    }

    private WebSocketSession socket() {
        WebSocketSession socket = mock(WebSocketSession.class);
        when(socket.getAttributes()).thenReturn(Map.of(
            "accountId", 7L, "authSessionId", "auth-session-1"));
        when(socket.getId()).thenReturn("conn-1");
        when(socket.isOpen()).thenReturn(true);
        return socket;
    }

    private void text(WebSocketSession socket, Map<String, Object> payload) throws Exception {
        handler.handleTextMessage(socket, new TextMessage(objectMapper.writeValueAsString(payload)));
    }
}
