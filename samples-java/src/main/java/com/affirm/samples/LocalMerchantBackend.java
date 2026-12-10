package com.affirm.samples;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Asks the merchant server in samples-java/scripts/connected_accounts_server.py for a session
 * code. That server holds the private key and refresh tokens; the app never sees them.
 */
final class LocalMerchantBackend {

    interface Callback {
        /** {@code sessionCode} is null when the customer can't be accelerated. */
        void onResult(@Nullable String sessionCode, @NonNull String detail);
    }

    // Reached through `adb reverse tcp:8765 tcp:8765`, on an emulator or a device.
    static final String URL = "http://localhost:8765/session-code";

    private static final int TIMEOUT_MS = 30_000;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    // Main thread only. A result is delivered only if no request started or was cancelled since.
    private int generation;
    @Nullable
    private Future<?> pending;

    /** Replaces any pending request and calls back on the main thread. */
    @MainThread
    void requestSessionCode(@NonNull String publicKey, @NonNull String accountLinkingId,
                            @NonNull String codeChallenge, @NonNull Callback callback) {
        cancel();
        final int request = generation;
        pending = executor.submit(() -> {
            String sessionCode = null;
            String detail;
            try {
                final JSONObject response = post(new JSONObject()
                        .put("public_key", publicKey)
                        .put("account_linking_id", accountLinkingId)
                        .put("code_challenge", codeChallenge));
                sessionCode = response.getString("session_code");
                detail = "session code issued for " + accountLinkingId
                        + " (" + response.optString("detail") + ")";
            } catch (IOException e) {
                detail = "can't reach " + URL + ", start the server and run `adb reverse "
                        + "tcp:8765 tcp:8765` (" + e.getMessage() + ")";
            } catch (ServerError | JSONException e) {
                detail = e.getMessage() != null ? e.getMessage() : e.toString();
            }
            final String result = sessionCode;
            final String message = detail;
            handler.post(() -> {
                if (request == generation) {
                    pending = null;
                    callback.onResult(result, message);
                }
            });
        });
    }

    /** Drops the pending request; its callback is not called. */
    @MainThread
    void cancel() {
        generation++;
        if (pending != null) {
            pending.cancel(true);
            pending = null;
        }
    }

    @MainThread
    void shutdown() {
        cancel();
        executor.shutdownNow();
    }

    @NonNull
    private static JSONObject post(@NonNull JSONObject body)
            throws IOException, JSONException, ServerError {
        final HttpURLConnection connection = (HttpURLConnection) new URL(URL).openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            final int status = connection.getResponseCode();
            final JSONObject response = new JSONObject(read(status < 400
                    ? connection.getInputStream() : connection.getErrorStream()));
            if (status >= 400) {
                throw new ServerError("Merchant server: " + response.optString("error",
                        "HTTP " + status));
            }
            return response;
        } finally {
            connection.disconnect();
        }
    }

    @NonNull
    private static String read(@Nullable InputStream in) throws IOException {
        if (in == null) {
            return "{}";
        }
        try (InputStream stream = in) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] buffer = new byte[4096];
            int n;
            while ((n = stream.read(buffer)) != -1) {
                out.write(buffer, 0, n);
            }
            return out.toString("UTF-8");
        }
    }

    private static final class ServerError extends Exception {
        ServerError(@NonNull String message) {
            super(message);
        }
    }
}
