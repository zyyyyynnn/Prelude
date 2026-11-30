package com.prelude.assets;

import java.time.Duration;

public interface ObjectStoragePort {

    void put(String objectKey, String mediaType, byte[] bytes);

    byte[] get(String objectKey);

    void delete(String objectKey);

    String presignGet(String objectKey, Duration ttl);
}
