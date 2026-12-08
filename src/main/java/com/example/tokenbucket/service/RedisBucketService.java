package com.example.tokenbucket.service;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;

@Service
public class RedisBucketService {

    private static final int CAPACITY = 5;
    private static final long REFILL_TIME = 60000; // 1 minute

    @Autowired
    private StringRedisTemplate redisTemplate;

    private boolean isRedisAvailable = true;

    // Thread-safe in-memory fallback data structures
    private final ConcurrentHashMap<String, InMemoryBucket> inMemoryBuckets = new ConcurrentHashMap<>();
    private final Set<String> inMemoryBlacklist = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, Long> inMemoryBans = new ConcurrentHashMap<>();

    @PostConstruct
    public void checkRedisAvailability() {
        try {
            // Simple operation to check connection
            redisTemplate.opsForValue().get("healthcheck");
            isRedisAvailable = true;
            System.out.println("✅ Redis connected successfully. Using Redis storage.");
        } catch (Exception e) {
            isRedisAvailable = false;
            System.err.println("⚠️ Redis connection failed: " + e.getMessage() + ". Falling back to in-memory storage.");
        }
    }

    public boolean allowRequest(String userId) {
        if (isRedisAvailable) {
            try {
                String key = "bucket:" + userId;
                String tokens = redisTemplate.opsForValue().get(key);

                if (tokens == null) {
                    redisTemplate.opsForValue().set(key, String.valueOf(CAPACITY), Duration.ofMillis(REFILL_TIME));
                    tokens = String.valueOf(CAPACITY);
                }

                int currentTokens = Integer.parseInt(tokens);

                if (currentTokens > 0) {
                    redisTemplate.opsForValue().decrement(key);
                    return true;
                }

                return false;
            } catch (Exception e) {
                isRedisAvailable = false;
                System.err.println("⚠️ Redis failed on allowRequest, switching to in-memory fallback: " + e.getMessage());
            }
        }
        return inMemoryBuckets.computeIfAbsent(userId, k -> new InMemoryBucket()).allowRequest();
    }

    // ---------- BLACKLIST ----------

    public boolean isBlacklisted(String userId) {
        if (isRedisAvailable) {
            try {
                return Boolean.TRUE.equals(
                    redisTemplate.opsForSet().isMember("blacklist_users", userId)
                );
            } catch (Exception e) {
                isRedisAvailable = false;
                System.err.println("⚠️ Redis failed on isBlacklisted, switching to in-memory fallback: " + e.getMessage());
            }
        }
        return inMemoryBlacklist.contains(userId);
    }

    public void addToBlacklist(String userId) {
        if (isRedisAvailable) {
            try {
                redisTemplate.opsForSet().add("blacklist_users", userId);
                return;
            } catch (Exception e) {
                isRedisAvailable = false;
                System.err.println("⚠️ Redis failed on addToBlacklist, switching to in-memory fallback: " + e.getMessage());
            }
        }
        inMemoryBlacklist.add(userId);
    }

    public void removeFromBlacklist(String userId) {
        if (isRedisAvailable) {
            try {
                redisTemplate.opsForSet().remove("blacklist_users", userId);
                return;
            } catch (Exception e) {
                isRedisAvailable = false;
                System.err.println("⚠️ Redis failed on removeFromBlacklist, switching to in-memory fallback: " + e.getMessage());
            }
        }
        inMemoryBlacklist.remove(userId);
    }

    // ---------- TEMPORARY BAN ----------

    public void banUser(String userId, long minutes) {
        if (isRedisAvailable) {
            try {
                redisTemplate.opsForValue()
                    .set("ban:" + userId, "1", Duration.ofMinutes(minutes));
                return;
            } catch (Exception e) {
                isRedisAvailable = false;
                System.err.println("⚠️ Redis failed on banUser, switching to in-memory fallback: " + e.getMessage());
            }
        }
        inMemoryBans.put(userId, System.currentTimeMillis() + minutes * 60 * 1000);
    }

    public boolean isBanned(String userId) {
        if (isRedisAvailable) {
            try {
                return redisTemplate.hasKey("ban:" + userId);
            } catch (Exception e) {
                isRedisAvailable = false;
                System.err.println("⚠️ Redis failed on isBanned, switching to in-memory fallback: " + e.getMessage());
            }
        }
        Long banExpiry = inMemoryBans.get(userId);
        if (banExpiry == null) {
            return false;
        }
        if (System.currentTimeMillis() < banExpiry) {
            return true;
        } else {
            inMemoryBans.remove(userId);
            return false;
        }
    }

    public void unbanUser(String userId) {
        if (isRedisAvailable) {
            try {
                redisTemplate.delete("ban:" + userId);
                return;
            } catch (Exception e) {
                isRedisAvailable = false;
                System.err.println("⚠️ Redis failed on unbanUser, switching to in-memory fallback: " + e.getMessage());
            }
        }
        inMemoryBans.remove(userId);
    }

    // Thread-safe helper class for in-memory token bucket rate limiting
    private static class InMemoryBucket {
        private int tokens;
        private long resetTime;

        InMemoryBucket() {
            this.tokens = CAPACITY;
            this.resetTime = System.currentTimeMillis() + REFILL_TIME;
        }

        synchronized boolean allowRequest() {
            long now = System.currentTimeMillis();
            if (now > resetTime) {
                tokens = CAPACITY;
                resetTime = now + REFILL_TIME;
            }
            if (tokens > 0) {
                tokens--;
                return true;
            }
            return false;
        }
    }
}
