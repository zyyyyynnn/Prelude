package com.prelude.voice.web;

public enum VoiceConnectionState {
    IDLE,
    RECORDING,
    TRANSCRIBING,
    AWAITING_CONFIRMATION,
    ANSWER_PROCESSING,
    CLOSED
}
