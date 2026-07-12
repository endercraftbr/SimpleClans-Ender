package net.endercraft.clanleague.redis;

import net.endercraft.clanleague.config.LeagueSettings;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.JedisPubSub;

import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LeagueRedisBus implements AutoCloseable {

    private final Logger logger;
    private final String channel;
    private final JedisPool pool;
    private Thread subscriberThread;
    private JedisPubSub subscriber;

    public LeagueRedisBus(Logger logger, LeagueSettings settings) {
        this.logger = logger;
        this.channel = settings.getRedisChannel();
        JedisPoolConfig config = new JedisPoolConfig();
        config.setMaxTotal(4);
        if (settings.getRedisPassword() == null || settings.getRedisPassword().isEmpty()) {
            this.pool = new JedisPool(config, settings.getRedisHost(), settings.getRedisPort(),
                    2000, null, settings.getRedisDatabase());
        } else {
            this.pool = new JedisPool(config, settings.getRedisHost(), settings.getRedisPort(),
                    2000, settings.getRedisPassword(), settings.getRedisDatabase());
        }
    }

    LeagueRedisBus(Logger logger, String channel, JedisPool pool) {
        this.logger = logger;
        this.channel = channel;
        this.pool = pool;
    }

    public void start(final Consumer<LeagueInvalidateEvent> onEvent) {
        subscriber = new JedisPubSub() {
            @Override
            public void onMessage(String ch, String message) {
                if (!channel.equals(ch)) {
                    return;
                }
                try {
                    onEvent.accept(LeagueInvalidateEvent.decode(message));
                } catch (Exception ex) {
                    logger.log(Level.WARNING, "Unable to decode league invalidation message", ex);
                }
            }
        };
        subscriberThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (!Thread.currentThread().isInterrupted()) {
                    try (Jedis jedis = pool.getResource()) {
                        jedis.subscribe(subscriber, channel);
                    } catch (Exception ex) {
                        if (!Thread.currentThread().isInterrupted()) {
                            logger.log(Level.WARNING, "League redis subscriber disconnected; retrying", ex);
                            try {
                                Thread.sleep(1000L);
                            } catch (InterruptedException interrupted) {
                                Thread.currentThread().interrupt();
                            }
                        }
                    }
                }
            }
        }, "ClanLeague-Redis");
        subscriberThread.setDaemon(true);
        subscriberThread.start();
    }

    public void publishPoints(String periodSlug, String groupId, long clanId) {
        publish(LeagueInvalidateEvent.encode(new LeagueInvalidateEvent(
                LeagueInvalidateEvent.Kind.POINTS, periodSlug, groupId, clanId)));
    }

    public void publishPeriod(String periodSlug) {
        publish(LeagueInvalidateEvent.encode(new LeagueInvalidateEvent(
                LeagueInvalidateEvent.Kind.PERIOD, periodSlug, null, null)));
    }

    private void publish(String payload) {
        try (Jedis jedis = pool.getResource()) {
            jedis.publish(channel, payload);
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Unable to publish league invalidation event", ex);
        }
    }

    @Override
    public void close() {
        if (subscriber != null) {
            try {
                subscriber.unsubscribe();
            } catch (Exception ignored) {
            }
        }
        if (subscriberThread != null) {
            subscriberThread.interrupt();
        }
        if (pool != null) {
            pool.close();
        }
    }
}
