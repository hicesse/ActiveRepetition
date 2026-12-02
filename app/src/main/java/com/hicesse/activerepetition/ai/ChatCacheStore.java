package com.hicesse.activerepetition.ai;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Local per-UID JSON file store for Card #00 chat history inside app-private filesDir.
 * Zero Firestore reads/writes; automatically removed by Android on uninstall or via Clear Cache.
 */
public final class ChatCacheStore {
    private static final String FILE_PREFIX = "card00_chat_";
    private static final String FILE_SUFFIX = ".json";

    private ChatCacheStore() {}

    public static final class CacheStats {
        private final int messageCount;
        private final long sizeBytes;

        public CacheStats(int messageCount, long sizeBytes) {
            this.messageCount = messageCount;
            this.sizeBytes = sizeBytes;
        }

        public int getMessageCount() {
            return messageCount;
        }

        public long getSizeBytes() {
            return sizeBytes;
        }
    }

    @NonNull
    static String sanitizeUid(@Nullable String uid) {
        if (uid == null || uid.trim().isEmpty()) return "anon";
        return uid.trim().replaceAll("[^A-Za-z0-9_-]", "_");
    }

    @NonNull
    public static File getCacheFile(@NonNull Context context, @Nullable String uid) {
        return new File(
                context.getApplicationContext().getFilesDir(),
                FILE_PREFIX + sanitizeUid(uid) + FILE_SUFFIX
        );
    }

    @NonNull
    public static List<ChatMessage> loadAndPrune(
            @NonNull Context context,
            @Nullable String uid,
            int retentionDays
    ) {
        return loadAndPrune(getCacheFile(context, uid), retentionDays, System.currentTimeMillis());
    }

    @NonNull
    public static synchronized List<ChatMessage> loadAndPrune(
            @NonNull File file,
            int retentionDays,
            long nowMs
    ) {
        if (!file.exists() || !file.isFile()) {
            return new ArrayList<>();
        }
        String raw = readTextFile(file);
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<>();
        }

        List<ChatMessage> decoded = ChatCacheCodec.decode(raw);
        List<ChatMessage> pruned = ChatRetentionPolicy.pruneExpired(decoded, retentionDays, nowMs);

        if (pruned.size() != decoded.size()) {
            if (pruned.isEmpty()) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            } else {
                save(file, pruned);
            }
        }
        return pruned;
    }

    public static void save(
            @NonNull Context context,
            @Nullable String uid,
            @NonNull List<ChatMessage> messages
    ) {
        save(getCacheFile(context, uid), messages);
    }

    public static synchronized void save(@NonNull File file, @NonNull List<ChatMessage> messages) {
        if (messages.isEmpty()) {
            if (file.exists()) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
            return;
        }

        List<ChatMessage> bounded = ChatRetentionPolicy.pruneExpired(
                messages,
                ChatRetentionPolicy.RETENTION_NEVER,
                System.currentTimeMillis()
        );
        String json = ChatCacheCodec.encode(bounded);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);

        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }

        File tmp = new File(parent, file.getName() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(bytes);
            fos.flush();
            try {
                fos.getFD().sync();
            } catch (IOException ignored) {
                // Best-effort sync
            }
        } catch (IOException ignored) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return;
        }

        if (!tmp.renameTo(file)) {
            // Fallback overwrite on filesystems where renameTo fails over existing file
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(bytes);
                fos.flush();
            } catch (IOException ignored) {
                // Ignore best-effort cache failure
            } finally {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        }
    }

    public static boolean clear(@NonNull Context context, @Nullable String uid) {
        return clear(getCacheFile(context, uid));
    }

    public static synchronized boolean clear(@NonNull File file) {
        return !file.exists() || file.delete();
    }

    @NonNull
    public static CacheStats getStats(
            @NonNull Context context,
            @Nullable String uid,
            int retentionDays
    ) {
        return getStats(getCacheFile(context, uid), retentionDays, System.currentTimeMillis());
    }

    @NonNull
    public static synchronized CacheStats getStats(
            @NonNull File file,
            int retentionDays,
            long nowMs
    ) {
        List<ChatMessage> messages = loadAndPrune(file, retentionDays, nowMs);
        long size = (file.exists() && file.isFile()) ? file.length() : 0L;
        return new CacheStats(messages.size(), size);
    }

    @Nullable
    private static String readTextFile(@NonNull File file) {
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            return null;
        }
    }
}
