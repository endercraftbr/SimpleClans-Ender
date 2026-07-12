package net.endercraft.clanleague.api;

import java.time.LocalDateTime;
import org.jetbrains.annotations.Nullable;

public final class LeaguePeriodView {

    private final long id;
    private final String slug;
    private final String displayName;
    private final String status;
    private final LocalDateTime startsAt;
    private final LocalDateTime endsAt;
    private final @Nullable String type;
    private final @Nullable LocalDateTime closedAt;

    public LeaguePeriodView(long id, String slug, String displayName, String status,
                            LocalDateTime startsAt, LocalDateTime endsAt) {
        this(id, slug, displayName, status, startsAt, endsAt, null, null);
    }

    public LeaguePeriodView(long id, String slug, String displayName, String status,
                            LocalDateTime startsAt, LocalDateTime endsAt,
                            @Nullable String type, @Nullable LocalDateTime closedAt) {
        this.id = id;
        this.slug = slug;
        this.displayName = displayName;
        this.status = status;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.type = type;
        this.closedAt = closedAt;
    }

    public long getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getStartsAt() {
        return startsAt;
    }

    public LocalDateTime getEndsAt() {
        return endsAt;
    }

    @Nullable
    public String getType() {
        return type;
    }

    @Nullable
    public LocalDateTime getClosedAt() {
        return closedAt;
    }
}
