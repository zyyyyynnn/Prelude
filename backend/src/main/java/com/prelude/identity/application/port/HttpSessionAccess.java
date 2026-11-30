package com.prelude.identity.application.port;

public interface HttpSessionAccess {

    String currentSessionId();

    Object attribute(String name);

    void attribute(String name, Object value);

    void removeAttribute(String name);
}
