package me.asu.uitl;

import java.time.Duration;
import java.util.*;

public class LruTtlCache<K,V> {

    private final long ttlMillis;
    private final int maxSize;

    private final LinkedHashMap<K, Entry<V>> map;

    public LruTtlCache(int maxSize, Duration ttl) {
        this.maxSize = maxSize;
        this.ttlMillis = ttl.toMillis();
        this.map = new LinkedHashMap<>(16, 0.75f, true) {
            protected boolean removeEldestEntry(Map.Entry<K, Entry<V>> eldest) {
                return size() > LruTtlCache.this.maxSize;
            }
        };
    }

    public synchronized V get(K k) {
        Entry<V> e = map.get(k);
        if (e == null) return null;
        if (System.currentTimeMillis() - e.ts > ttlMillis) {
            map.remove(k);
            return null;
        }
        return e.v;
    }

    public synchronized void put(K k, V v) {
        map.put(k, new Entry<>(v, System.currentTimeMillis()));
    }

    public synchronized void putAll(Map<K,V> kv) {
        long now = System.currentTimeMillis();
        for (var e : kv.entrySet()) {
            map.put(e.getKey(), new Entry<>(e.getValue(), now));
        }
    }

    public synchronized void invalidateAll() { map.clear(); }

    private record Entry<V>(V v, long ts) {}
}