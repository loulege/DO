package com.local.myrili;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 短时间去重：只压掉系统对同一条消息的重复推送。
 * 只存在内存里，重启即清空；几分钟后重发同一条不会被拦。
 */
public final class RecentWindow {

    public static final long DEFAULT_MS = 90L * 1000L;

    private final LinkedHashMap<String, Long> seen = new LinkedHashMap<String, Long>();

    public synchronized boolean accept(String key, long nowMs, long windowMs) {
        if (key == null) return true;
        Long last = seen.get(key);
        if (last != null && nowMs - last < windowMs) return false;
        seen.put(key, nowMs);
        while (seen.size() > 50) {
            String oldest = seen.keySet().iterator().next();
            seen.remove(oldest);
        }
        return true;
    }

    public synchronized void clear() { seen.clear(); }

    public synchronized int size() { return seen.size(); }
}
