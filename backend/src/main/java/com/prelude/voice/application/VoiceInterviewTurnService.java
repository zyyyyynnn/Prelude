package com.prelude.voice.application;

import com.prelude.SessionKeyedSerialExecutor;
import com.prelude.interview.application.port.InterviewSessionGuard;
import com.prelude.interview.application.port.InterviewTurnCommand;
import com.prelude.interview.application.port.InterviewTurnPort;
import com.prelude.interview.application.port.InterviewTurnResult;
import com.prelude.interview.application.port.InterviewTurnSink;
import com.prelude.interview.application.port.JudgeOutcome;
import com.prelude.interview.application.port.InterviewUserTurnSnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class VoiceInterviewTurnService {

    private static final long TTS_AWAIT_SECONDS = 30L;

    private final VoicePort voiceService;
    private final InterviewSessionGuard interviewSessionGuard;
    private final InterviewTurnPort interviewTurnPort;
    @Qualifier("voiceTurnExecutor")
    private final SessionKeyedSerialExecutor voiceTurnExecutor;
    @Qualifier("ttsTaskExecutor")
    private final SessionKeyedSerialExecutor ttsTaskExecutor;

    public void transcribe(Long accountId, Long sessionId, byte[] audioBytes, VoiceTurnEventSink sink) {
        voiceTurnExecutor.executeForSession(sessionId, () -> runTranscription(accountId, sessionId, audioBytes, sink));
    }

    private boolean requireOngoing(Long accountId, Long sessionId, VoiceTurnEventSink sink) {
        if (!sink.isCurrent()) {
            return false;
        }
        if (!interviewSessionGuard.isOngoing(accountId, sessionId)) {
            sink.error("面试会话不可用，请刷新后重试");
            sink.invalidate();
            return false;
        }
        return true;
    }

    private void runTranscription(Long accountId, Long sessionId, byte[] audioBytes, VoiceTurnEventSink sink) {
        boolean transcriptReady = false;
        try {
            if (!requireOngoing(accountId, sessionId, sink)) {
                return;
            }

            sink.status("stt_processing");
            String transcribed = voiceService.speechToText(accountId, audioBytes, "voice.webm");
            if (transcribed == null || transcribed.trim().isEmpty()) {
                sink.error("没有识别到语音内容，请重试或使用文字输入");
                return;
            }
            if (!sink.isCurrent()) {
                return;
            }
            sink.transcriptReady(transcribed.trim());
            transcriptReady = true;
        } catch (RuntimeException error) {
            log.error("Voice transcription failed", error);
            sink.error("网络状况不佳，已为您切回文字模式");
        } finally {
            if (!transcriptReady) {
                sink.transcriptionFinished();
            }
        }
    }

    public void processConfirmedAnswer(Long accountId, Long sessionId, String content, VoiceTurnEventSink sink) {
        voiceTurnExecutor.executeForSession(sessionId, () -> runConfirmedAnswer(accountId, sessionId, content, sink));
    }

    private void runConfirmedAnswer(Long accountId, Long sessionId, String content, VoiceTurnEventSink sink) {
        try {
            if (!requireOngoing(accountId, sessionId, sink)) {
                return;
            }

            sink.status("tts_processing");

            StringBuilder sentenceBuilder = new StringBuilder();
            List<CompletableFuture<Void>> ttsFutures = new ArrayList<>();
            AtomicBoolean ttsFailed = new AtomicBoolean(false);
            AtomicBoolean ttsTimedOut = new AtomicBoolean(false);

            InterviewTurnResult result = interviewTurnPort.execute(
                new InterviewTurnCommand(sessionId, accountId, content, false),
                new InterviewTurnSink() {
                    @Override
                    public void userAccepted(InterviewUserTurnSnapshot userTurn) {
                        sink.userAccepted(userTurn.messageId(), userTurn.content());
                    }

                    @Override
                    public void assistantDelta(String delta) {
                        if (!sink.isCurrent()) {
                            throw new VoiceSessionRevokedException();
                        }
                        sink.assistantText(delta);
                        sentenceBuilder.append(delta);
                        String sentence = extractSentenceIfComplete(sentenceBuilder);
                        if (sentence != null && !sentence.trim().isEmpty() && !ttsFailed.get() && sink.isCurrent()) {
                            ttsFutures.add(submitTtsTask(
                                sessionId,
                                () -> synthesizeSentence(accountId, sentence, sink, ttsFailed, ttsTimedOut)
                            ));
                        }
                    }
                }
            );

            String remaining = sentenceBuilder.toString();
            if (!remaining.trim().isEmpty() && !ttsFailed.get() && sink.isCurrent()) {
                ttsFutures.add(submitTtsTask(
                    sessionId,
                    () -> synthesizeSentence(accountId, remaining, sink, ttsFailed, ttsTimedOut)
                ));
            }
            awaitTtsFutures(ttsFutures, TTS_AWAIT_SECONDS, sessionId, sink, ttsFailed, ttsTimedOut);

            if (sink.isCurrent()) {
                triggerJudge(result.session().sessionId(), result.userTurn(), sink);
                interviewTurnPort.summarizeIfNeeded(result.session().sessionId());
            }
        } catch (VoiceSessionRevokedException ignored) {
            log.debug("Voice turn stopped after the originating session was revoked");
        } catch (RuntimeException error) {
            log.error("Voice turn processing chain crashed", error);
            sink.error("网络状况不佳，已为您切回文字模式");
        } finally {
            sink.turnFinished();
        }
    }

    private CompletableFuture<Void> submitTtsTask(Long sessionId, Runnable task) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        ttsTaskExecutor.executeForSession(sessionId, () -> {
            try {
                task.run();
                future.complete(null);
            } catch (RuntimeException error) {
                future.completeExceptionally(error);
            }
        });
        return future;
    }

    private void synthesizeSentence(
        Long accountId,
        String sentence,
        VoiceTurnEventSink sink,
        AtomicBoolean ttsFailed,
        AtomicBoolean ttsTimedOut
    ) {
        if (ttsFailed.get() || ttsTimedOut.get() || !sink.isCurrent()) {
            return;
        }
        try {
            byte[] speechBytes = voiceService.textToSpeech(accountId, sentence);
            if (speechBytes != null && speechBytes.length > 0 && !ttsFailed.get() && !ttsTimedOut.get()) {
                sink.audio(Base64.getEncoder().encodeToString(speechBytes));
            }
        } catch (RuntimeException error) {
            log.warn("TTS generation failed, fallback to text-only: {}", error.getMessage());
            log.debug("TTS generation failure detail", error);
            ttsFailed.set(true);
            sink.error("语音合成失败，继续显示文字回答", false);
        }
    }

    void awaitTtsFutures(
        List<CompletableFuture<Void>> futures,
        long timeoutSeconds,
        Long sessionId,
        VoiceTurnEventSink sink,
        AtomicBoolean ttsFailed,
        AtomicBoolean ttsTimedOut
    ) {
        if (futures.isEmpty()) {
            return;
        }
        try {
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                .get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException timeout) {
            ttsTimedOut.set(true);
            ttsFailed.set(true);
            if (timeoutSeconds <= 0) {
                log.debug("TTS await timed out immediately for session {}", sessionId);
            } else {
                log.warn("TTS await timed out after {}s for session {}", timeoutSeconds, sessionId);
            }
            sink.error("语音合成失败，继续显示文字回答", false);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            ttsTimedOut.set(true);
            ttsFailed.set(true);
            sink.error("语音合成失败，继续显示文字回答", false);
        } catch (ExecutionException executionFailure) {
            log.debug("TTS synthesis raised during turn for session {}: {}", sessionId, executionFailure.getMessage());
        }
    }

    private void triggerJudge(Long sessionId, InterviewUserTurnSnapshot userTurn, VoiceTurnEventSink sink) {
        if (userTurn == null) {
            return;
        }
        try {
            JudgeOutcome outcome = interviewTurnPort.judgeAndPersist(sessionId, userTurn.messageId());
            if (outcome.status() == JudgeOutcome.Status.COMPLETED) {
                sink.judge(outcome.result().score(), outcome.result().hint());
            }
        } catch (RuntimeException error) {
            log.warn("Failed to update and push message score/hint in voice mode", error);
        }
    }

    private static final class VoiceSessionRevokedException extends RuntimeException {
    }

    private String extractSentenceIfComplete(StringBuilder builder) {
        String text = builder.toString();
        int cutIndex = -1;
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == '。' || character == '？' || character == '！' || character == '；' || character == '\n'
                || character == '.' || character == '?' || character == '!' || character == ';') {
                cutIndex = index;
            }
        }
        if (cutIndex == -1) {
            return null;
        }
        String sentence = text.substring(0, cutIndex + 1);
        builder.delete(0, cutIndex + 1);
        return sentence;
    }
}
