package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.OutboxRecord;

import java.util.List;
import java.util.UUID;

public interface OutboxSource {

    List<OutboxRecord> findUnpublished(int limit) throws Exception;

    void markPublished(UUID eventId, String streamId) throws Exception;

    void markPublishFailure(UUID eventId, String error) throws Exception;
}
