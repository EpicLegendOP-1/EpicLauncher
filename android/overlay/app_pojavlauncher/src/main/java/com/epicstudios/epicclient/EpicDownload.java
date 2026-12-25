package com.epicstudios.epicclient;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Downloads that survive a bad connection: they continue where they stopped, also after the app was closed.
 * Plain Java without Android classes, so android/test-download.sh can test it on a computer.
 */
public final class EpicDownload {
    public interface Progress { void update(long done, long total); }

    /** Tries in a row that bring nothing new before giving up: about a minute without internet. */
    static final int TRIES = 8;
    static int connectTimeout = 15_000, readTimeout = 30_000;
    static double patience = 1;

    private static final ConcurrentHashMap<String, Object> LOCKS = new ConcurrentHashMap<>();

    private EpicDownload() {}

    /** Downloads into target, which only changes when the whole file has arrived. */
    public static void file(String url, File target, Progress progress) throws IOException { file(url, target, progress, TRIES); }

    public static void file(String url, File target, Progress progress, int tries) throws IOException {
        long asked = System.currentTimeMillis();
        // A new start can meet the threads of one that failed; two must not write the same file
        synchronized (LOCKS.computeIfAbsent(target.getAbsolutePath(), k -> new Object())) {
            if (target.isFile() && target.lastModified() > asked) return;
            File parent = target.getAbsoluteFile().getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) throw new IOException("Could not create " + parent);
            File part = new File(target.getPath() + ".part"), info = new File(target.getPath() + ".part.info");
            long best = part.length();
            for (int fails = 0; ; ) {
                try {
                    connect(url, part, info, progress);
                    break;
                } catch (Refused e) {
                    throw e.asIOException();
                } catch (IOException e) {
                    long now = part.length();
                    if (now > best) { best = now; fails = 0; } else fails++;
                    if (fails >= tries) throw broken("Could not finish downloading " + target.getName(), url, e);
                    pause(Math.min(10_000, 600L << fails));
                }
            }
            info.delete();
            if (!part.renameTo(target)) {
                target.delete();
                if (!part.renameTo(target)) throw new IOException("Could not save " + target.getName());
            }
        }
    }

    /** Reads a small answer completely, again when the connection breaks. */
    public static byte[] bytes(String url) throws IOException {
        for (int i = 0; ; i++) {
            HttpURLConnection connection = open(url);
            try {
                check(connection, url);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = connection.getInputStream()) { copy(in, out, 0, -1, null); }
                // gone when Android has unpacked the answer; that notices a missing end by itself
                String length = connection.getHeaderField("Content-Length");
                if (length != null && Long.parseLong(length.trim()) != out.size()) throw new IOException("the connection ended early");
                return out.toByteArray();
            } catch (Refused e) {
                throw e.asIOException();
            } catch (IOException e) {
                if (i >= 3) throw broken("Could not load what the app needs", url, e);
                pause(500L << i);
            } finally {
                connection.disconnect();
            }
        }
    }

    /** One connection. It continues the part only while the server says that it still has the same file. */
    private static void connect(String url, File part, File info, Progress progress) throws IOException {
        long have = part.length();
        String[] known = have > 0 ? read(info).split("\n") : new String[0]; // address, version
        boolean same = known.length == 2 && known[0].equals(url);
        HttpURLConnection connection = open(url);
        try {
            connection.setRequestProperty("Accept-Encoding", "identity");
            if (same) {
                connection.setRequestProperty("Range", "bytes=" + have + "-");
                connection.setRequestProperty("If-Range", known[1]);
            }
            int code = connection.getResponseCode();
            if (code == 416) { part.delete(); throw new IOException("the server has a different file now"); }
            check(connection, url);
            boolean more = code == 206;
            String range = connection.getHeaderField("Content-Range");
            if (more && (range == null || !range.startsWith("bytes " + have + "-"))) { part.delete(); throw new IOException("the server sent a wrong part"); }
            long start = more ? have : 0;
            String length = connection.getHeaderField("Content-Length");
            long total = length == null ? -1 : start + Long.parseLong(length.trim());
            if (!more) {
                part.delete();
                String etag = connection.getHeaderField("ETag");
                String version = etag != null && etag.startsWith("\"") ? etag : connection.getHeaderField("Last-Modified");
                try (OutputStream out = new FileOutputStream(info)) { out.write((url + "\n" + (version == null ? "" : version)).getBytes(StandardCharsets.UTF_8)); }
            }
            long done;
            try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(part, more)) { done = copy(in, out, start, total, progress); }
            if (total >= 0 && done != total) throw new IOException("the connection ended early");
        } finally {
            connection.disconnect();
        }
    }

    private static long copy(InputStream in, OutputStream out, long done, long total, Progress progress) throws IOException {
        byte[] buffer = new byte[32 * 1024];
        for (int n; (n = in.read(buffer)) != -1; ) {
            out.write(buffer, 0, n);
            done += n;
            if (progress != null) progress.update(done, total);
            if (Thread.currentThread().isInterrupted()) throw new Refused(new InterruptedIOException("stopped"));
        }
        return done;
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(connectTimeout);
        connection.setReadTimeout(readTimeout);
        connection.setRequestProperty("User-Agent", "EpicClient-Android");
        return connection;
    }

    private static void check(HttpURLConnection connection, String url) throws IOException {
        int code = connection.getResponseCode();
        if (code >= 200 && code < 300) return;
        if (code == 408 || code == 429 || code >= 500) throw new IOException("the server answered " + code);
        // the download mirrors look for exactly this exception before they try another server
        throw new Refused(code == 404 || code == 410 ? new FileNotFoundException(url) : new IOException(url + " answered " + code));
    }

    private static String read(File file) {
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            copy(in, out, 0, -1, null);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static void pause(long ms) throws IOException {
        try {
            Thread.sleep((long) (ms * patience));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("stopped");
        }
    }

    private static IOException broken(String what, String url, IOException e) throws IOException {
        String why = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return new BrokenConnection(what + ": the connection to " + new URL(url).getHost() + " keeps breaking (" + why + "). Check your internet, or try another Wi-Fi or mobile data.", e);
    }

    /** The internet was gone too long; the file itself is fine. */
    public static final class BrokenConnection extends IOException {
        BrokenConnection(String message, IOException cause) { super(message, cause); }
    }

    /** Trying again would not help. */
    private static final class Refused extends IOException {
        Refused(IOException cause) { super(cause); }
        IOException asIOException() { return (IOException) getCause(); }
    }
}
