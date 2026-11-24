package com.affirm.samples;

import android.app.Activity;
import android.app.Application;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.affirm.android.CheckoutActivity;

import java.io.InputStream;
import java.util.Scanner;

/**
 * Test only: once the SDK's checkout activity has loaded checkout, replaces it with a page that
 * asks for the camera, the microphone or both, so the SDK answers those requests. The SDK does not
 * expose its WebView, so it is looked up by the SDK's view id.
 */
final class MediaTestPageLoader implements Application.ActivityLifecycleCallbacks {

    private static final long TIMEOUT_MS = 30_000;
    private static final long POLL_MS = 500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable onTimeout;
    private boolean armed;
    private long deadline;
    @Nullable
    private Activity checkoutActivity;

    MediaTestPageLoader(@NonNull Runnable onTimeout) {
        this.onTimeout = onTimeout;
    }

    /** Opens the test page in the next checkout activity that loads checkout. */
    void arm() {
        armed = true;
        deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
    }

    void disarm() {
        armed = false;
        handler.removeCallbacks(poll);
    }

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (!armed || checkoutActivity == null) {
                return;
            }
            final WebView webView = checkoutActivity.findViewById(com.affirm.android.R.id.webview);
            final String current = webView == null ? null : webView.getUrl();
            // The SDK loads the checkout URL once the checkout is created; a page loaded earlier
            // would be replaced.
            if (current != null && current.startsWith("https://")) {
                armed = false;
                LogPanel.mark("Open the media test page");
                // The SDK only answers media requests on uk.affirm.com pages, so the page gets the
                // checkout's origin. It needs a UK public key.
                final String base = "https://" + Uri.parse(current).getHost();
                webView.loadDataWithBaseURL(base, readPage(checkoutActivity), "text/html",
                        "UTF-8", base);
            } else if (SystemClock.elapsedRealtime() < deadline) {
                handler.postDelayed(this, POLL_MS);
            } else {
                armed = false;
                onTimeout.run();
            }
        }
    };

    @NonNull
    private static String readPage(@NonNull Activity activity) {
        final InputStream page = activity.getResources().openRawResource(R.raw.media_test_page);
        try (Scanner scanner = new Scanner(page, "UTF-8")) {
            return scanner.useDelimiter("\\A").next();
        }
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        if (armed && activity instanceof CheckoutActivity) {
            checkoutActivity = activity;
            handler.post(poll);
        }
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (activity == checkoutActivity) {
            handler.removeCallbacks(poll);
            checkoutActivity = null;
        }
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity,
                                            @NonNull Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
    }
}
