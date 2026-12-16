package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LeagueRankingCalculator {

    public List<LeagueStanding> rank(List<LeaguePointEntry> entries) {
        Map<LeagueClanRef, List<LeaguePointEntry>> entriesByClan = new HashMap<>();
        for (LeaguePointEntry entry : entries) {
            List<LeaguePointEntry> clanEntries = entriesByClan.get(entry.getClan());
            if (clanEntries == null) {
                clanEntries = new ArrayList<>();
                entriesByClan.put(entry.getClan(), clanEntries);
            }
            clanEntries.add(entry);
        }

        List<LeagueStanding> standings = new ArrayList<>();
        for (Map.Entry<LeagueClanRef, List<LeaguePointEntry>> clanEntry : entriesByClan.entrySet()) {
            standings.add(toStanding(clanEntry.getValue()));
        }

        Collections.sort(standings, new Comparator<LeagueStanding>() {
            @Override
            public int compare(LeagueStanding left, LeagueStanding right) {
                int points = Integer.compare(right.getPoints(), left.getPoints());
                if (points != 0) {
                    return points;
                }
                int reached = compareReachedAt(left.getTieBreakerAt(), right.getTieBreakerAt());
                if (reached != 0) {
                    return reached;
                }
                int group = left.getClanGroupId().compareToIgnoreCase(right.getClanGroupId());
                if (group != 0) {
                    return group;
                }
                return Long.compare(left.getClanId(), right.getClanId());
            }
        });

        List<LeagueStanding> positioned = new ArrayList<>();
        for (int i = 0; i < standings.size(); i++) {
            LeagueStanding standing = standings.get(i);
            positioned.add(new LeagueStanding(i + 1, standing.getPeriodId(), standing.getClan(),
                    standing.getGroupDisplayNameSnapshot(), standing.getPoints(), standing.getTieBreakerAt(),
                    standing.getEntryCount()));
        }
        return positioned;
    }

    private LeagueStanding toStanding(List<LeaguePointEntry> entries) {
        Collections.sort(entries, new Comparator<LeaguePointEntry>() {
            @Override
            public int compare(LeaguePointEntry left, LeaguePointEntry right) {
                int created = left.getCreatedAt().compareTo(right.getCreatedAt());
                if (created != 0) {
                    return created;
                }
                return Long.compare(left.getId(), right.getId());
            }
        });

        int finalTotal = 0;
        for (LeaguePointEntry entry : entries) {
            finalTotal += entry.getPointsDelta();
        }

        int runningTotal = 0;
        LocalDateTime reachedAt = null;
        for (LeaguePointEntry entry : entries) {
            runningTotal += entry.getPointsDelta();
            if (runningTotal == finalTotal) {
                reachedAt = entry.getCreatedAt();
                break;
            }
        }

        LeaguePointEntry latest = entries.get(entries.size() - 1);
        return new LeagueStanding(0, latest.getPeriodId(), latest.getClan(),
                latest.getGroupDisplayNameSnapshot(), finalTotal, reachedAt, entries.size());
    }

    private int compareReachedAt(LocalDateTime left, LocalDateTime right) {
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        return left.compareTo(right);
    }
}
