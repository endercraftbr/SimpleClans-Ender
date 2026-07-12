package net.endercraft.clanleague.api;

import java.time.LocalDateTime;

public final class LeaguePeriodView {

    private final long id;
    private final String slug;
    private final String displayName;
    private final String status;
    private final LocalDateTime startsAt;
    private final LocalDateTime endsAt;

    public LeaguePeriodView(long id, String slug, String displayName, String status,
                            LocalDateTime startsAt, LocalDateTime endsAt) {
        this.id = id;
        this.slug = slug;
        this.displayName = displayName;
        this.status = status;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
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
}
