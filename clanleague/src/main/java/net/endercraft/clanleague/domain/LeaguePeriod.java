package net.endercraft.clanleague.domain;

import java.time.LocalDateTime;

public final class LeaguePeriod {

    private final long id;
    private final LeaguePeriodType type;
    private final String slug;
    private final String displayName;
    private final LocalDateTime startsAt;
    private final LocalDateTime endsAt;
    private final LeaguePeriodStatus status;
    private final LocalDateTime closedAt;
    private final String closedBy;
    private final LocalDateTime createdAt;
    private final String createdBy;

    public LeaguePeriod(long id, LeaguePeriodType type, String slug, String displayName,
                        LocalDateTime startsAt, LocalDateTime endsAt, LeaguePeriodStatus status,
                        LocalDateTime closedAt, String closedBy,
                        LocalDateTime createdAt, String createdBy) {
        this.id = id;
        this.type = type;
        this.slug = slug;
        this.displayName = displayName;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.status = status;
        this.closedAt = closedAt;
        this.closedBy = closedBy;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
    }

    public long getId() {
        return id;
    }

    public LeaguePeriodType getType() {
        return type;
    }

    public String getSlug() {
        return slug;
    }

    public String getDisplayName() {
        return displayName;
    }

    public LocalDateTime getStartsAt() {
        return startsAt;
    }

    public LocalDateTime getEndsAt() {
        return endsAt;
    }

    public LeaguePeriodStatus getStatus() {
        return status;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public String getClosedBy() {
        return closedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public LeaguePeriod withStatus(LeaguePeriodStatus newStatus, LocalDateTime newClosedAt, String newClosedBy) {
        return new LeaguePeriod(id, type, slug, displayName, startsAt, endsAt, newStatus,
                newClosedAt, newClosedBy, createdAt, createdBy);
    }
}
