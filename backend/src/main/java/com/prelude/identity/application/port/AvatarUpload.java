package com.prelude.identity.application.port;

public record AvatarUpload(String fileName, String mediaType, byte[] content) {

    public boolean isEmpty() {
        return content == null || content.length == 0;
    }
}
