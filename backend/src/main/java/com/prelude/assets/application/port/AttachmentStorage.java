package com.prelude.assets.application.port;

import java.util.List;

public interface AttachmentStorage {

    AttachmentRow findUnboundOwned(Long accountId, Long attachmentId);

    /** Every owned, still-unbound attachment among {@code attachmentIds}, in id order. */
    List<AttachmentRow> findUnboundOwned(Long accountId, List<Long> attachmentIds);

    List<AttachmentRow> listByScope(Long accountId, String scopeType, Long scopeId);

    int bindToScope(Long accountId, List<Long> attachmentIds, String scopeType, Long scopeId);

    List<AttachmentRow> deleteScope(Long accountId, String scopeType, Long scopeId);

    AttachmentRow insert(AttachmentRow stored);

    int deleteUnboundOwned(Long accountId, Long attachmentId);

    record AttachmentRow(
        Long id,
        Long accountId,
        Long assetId,
        String fileName,
        String extractedText,
        String scopeType,
        Long scopeId
    ) {
    }
}
