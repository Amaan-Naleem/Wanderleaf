package com.amaannaleem.wanderleaf.data;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Background work and simple HTTP calls. */
public final class Net {
    public interface Done<T> {
        /** Exactly one of the two is set, except that a job may return null. */
        void run(T result, Exception error);
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final ExecutorService SYNC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Net() {
    }

    public static <T> void run(Callable<T> job, Done<T> done) {
        run(POOL, job, done);
    }

    /** Syncing has its own line, so a slow sync never blocks the map or the pictures. */
    public static <T> void sync(Callable<T> job, Done<T> done) {
        run(SYNC, job, done);
    }

    private static <T> void run(ExecutorService pool, Callable<T> job, Done<T> done) {
        pool.execute(() -> {
            T value = null;
            Exception error = null;
            try {
                value = job.call();
            } catch (Exception e) {
                error = e;
            }
            T v = value;
            Exception x = error;
            MAIN.post(() -> done.run(v, x));
        });
    }

    public static void ui(Runnable r) {
        MAIN.post(r);
    }

    @SuppressWarnings("deprecation")
    public static boolean online(Context c) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo i = m.getActiveNetworkInfo();
        return i != null && i.isConnected();
    }

    public static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String get(String url) throws IOException {
        return call(url, null, null, null);
    }

    public static String call(String url, String body, String headerName, String headerValue) throws IOException {
        return call(url, body, headerName, headerValue, 40000);
    }

    public static String post(String url, String body, int waitMs) throws IOException {
        return call(url, body, null, null, waitMs);
    }

    private static String call(String url, String body, String headerName, String headerValue, int waitMs) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(Math.min(15000, waitMs));
        h.setReadTimeout(waitMs);
        h.setRequestProperty("User-Agent", "Wanderleaf/1.0 (Android travel app)");
        if (headerName != null) h.setRequestProperty(headerName, headerValue);
        try {
            if (body != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type",
                        body.startsWith("{") ? "application/json" : "application/x-www-form-urlencoded");
                h.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
            }
            int code = h.getResponseCode();
            if (code >= 400) throw new IOException("The service answered with error " + code);
            return new String(bytes(h.getInputStream()), StandardCharsets.UTF_8);
        } finally {
            h.disconnect();
        }
    }

    public static byte[] download(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(40000);
        h.setRequestProperty("User-Agent", "Wanderleaf/1.0 (Android travel app)");
        try {
            if (h.getResponseCode() >= 400) throw new IOException("The service answered with error " + h.getResponseCode());
            return bytes(h.getInputStream());
        } finally {
            h.disconnect();
        }
    }

    public static byte[] bytes(InputStream in) throws IOException {
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = s.read(b)) > 0) out.write(b, 0, n);
            return out.toByteArray();
        }
    }
}