package com.epicstudios.epicclient;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/** Run with android/test-download.sh */
public class EpicDownloadTest {
    interface Handler { void answer(HttpExchange x, int hit) throws Exception; }
    interface Body { void run() throws Exception; }

    static final byte[] FILE = new byte[1_000_000];
    static final List<String> ranges = new CopyOnWriteArrayList<>();
    static Handler handler;
    static String url;
    static File dir;
    static volatile boolean broken;

    /** Sends up to n bytes from where the app asked, then cuts the connection when that wasn't the rest. */
    static void part(HttpExchange x, byte[] file, String tag, int n) throws IOException {
        String range = x.getRequestHeaders().getFirst("Range");
        int at = range != null && tag.equals(x.getRequestHeaders().getFirst("If-Range")) ? Integer.parseInt(range.replaceAll("\\D", "")) : 0;
        x.getResponseHeaders().set("ETag", tag);
        if (at > 0) x.getResponseHeaders().set("Content-Range", "bytes " + at + "-" + (file.length - 1) + "/" + file.length);
        x.sendResponseHeaders(at > 0 ? 206 : 200, file.length - at);
        x.getResponseBody().write(file, at, Math.min(n, file.length - at));
        x.getResponseBody().flush();
        x.close(); // closing early cuts the connection
    }

    static void test(String name, Handler h, Body body) throws Exception {
        handler = h;
        ranges.clear();
        dir = Files.createTempDirectory("epic").toFile();
        body.run();
        System.out.println("ok - " + name);
    }

    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what + " " + ranges); }
    static boolean same(File f, byte[] want) throws IOException { return Arrays.equals(Files.readAllBytes(f.toPath()), want); }

    public static void main(String[] args) {
        try { all(); } catch (Throwable e) { e.printStackTrace(); System.exit(1); }
        System.exit(0);
    }

    static void all() throws Exception {
        new Random(1).nextBytes(FILE);
        EpicDownload.patience = 0.01;
        EpicDownload.readTimeout = 300;
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; }));
        server.createContext("/", x -> {
            String range = x.getRequestHeaders().getFirst("Range");
            ranges.add(range == null ? "" : range);
            try { handler.answer(x, ranges.size()); } catch (IOException e) { x.close(); } catch (Exception e) { throw new IOException(e); }
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort() + "/modules";

        test("a connection that is cut again and again", (x, n) -> part(x, FILE, "\"a\"", 90_000), () -> {
            File f = new File(dir, "modules");
            EpicDownload.file(url, f, null);
            check(same(f, FILE) && ranges.size() == 12 && ranges.get(1).equals("bytes=90000-"), "must continue");
            check(dir.list().length == 1, "nothing may be left over");
        });
        test("a connection that goes silent", (x, n) -> {
            if (n > 1) { part(x, FILE, "\"a\"", FILE.length); return; }
            x.sendResponseHeaders(200, FILE.length); x.getResponseBody().write(FILE, 0, 1000); x.getResponseBody().flush(); Thread.sleep(3000);
        }, () -> { File f = new File(dir, "modules"); EpicDownload.file(url, f, null); check(same(f, FILE), "must finish"); });
        broken = true;
        test("a new start of the app continues", (x, n) -> { if (n == 1) part(x, FILE, "\"a\"", 400_000); else if (broken) x.close(); else part(x, FILE, "\"a\"", FILE.length); }, () -> {
            File f = new File(dir, "modules");
            try { EpicDownload.file(url, f, null); check(false, "must give up"); } catch (IOException e) { check(e.getMessage().contains("keeps breaking"), e.getMessage()); }
            check(!f.exists(), "no half file");
            broken = false;
            ranges.clear();
            EpicDownload.file(url, f, null);
            check(same(f, FILE) && ranges.get(0).equals("bytes=400000-"), "must continue");
        });
        byte[] other = FILE.clone(); other[5]++;
        test("a file that changed on the server starts again", (x, n) -> part(x, n < 3 ? FILE : other, n < 3 ? "\"a\"" : "\"b\"", 400_000), () -> {
            File f = new File(dir, "modules"); EpicDownload.file(url, f, null); check(same(f, other), "must be the new file");
        });
        test("a missing file fails at once", (x, n) -> { x.sendResponseHeaders(404, -1); x.close(); }, () -> {
            try { EpicDownload.file(url, new File(dir, "modules"), null); check(false, "must fail"); } catch (FileNotFoundException e) { check(ranges.size() == 1, "one try"); }
        });
        test("two starts at once load the file once", (x, n) -> { Thread.sleep(100); part(x, FILE, "\"a\"", FILE.length); }, () -> {
            File f = new File(dir, "modules");
            Thread t = new Thread(() -> { try { EpicDownload.file(url, f, null); } catch (IOException e) { throw new RuntimeException(e); } });
            t.start(); EpicDownload.file(url, f, null); t.join(); check(same(f, FILE) && ranges.size() == 1, "one download");
        });
        test("small answers are asked for again", (x, n) -> part(x, FILE, "\"a\"", n < 3 ? 1000 : FILE.length), () -> check(Arrays.equals(EpicDownload.bytes(url), FILE), "must be whole"));
    }
}
