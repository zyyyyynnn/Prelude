package com.prelude.voice.application;

/**
 * Callback surface for the voice turn processing pipeline.
 *
 * The WebSocket handler supplies an implementation that maps each event back
 * onto the existing JSON wire protocol. The turn service stays decoupled from
 * Spring's WebSocketSession.
 */
public interface VoiceTurnEventSink {

    void status(String status);

    void userAccepted(long messageId, String content);

    void assistantText(String chunk);

    void audio(String base64Audio);

    void judge(int score, String hint);

    void error(String message, boolean terminal);

    default void error(String message) {
        error(message, true);
    }

    boolean isCurrent();

    void invalidate();

    void transcriptReady(String text);

    void transcriptionFinished();

    void turnFinished();
}
