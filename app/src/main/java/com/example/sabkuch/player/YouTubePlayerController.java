package com.example.sabkuch.player;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.util.regex.Pattern;

public class YouTubePlayerController {
    private static final Pattern VALID_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{5,20}$");

    private final WebView webView;
    private long activeVideoId = -1L;
    private String activeYoutubeId = null;
    private FrameLayout currentHost = null;
    private boolean inFullscreen = false;
    private View customView = null;
    private WebChromeClient.CustomViewCallback customViewCallback = null;

    public interface FullscreenListener {
        void onEnterWebCustomView(View view);
        void onExitWebCustomView();
    }

    @SuppressLint("SetJavaScriptEnabled")
    public YouTubePlayerController(Context context, FullscreenListener listener) {
        this.webView = new WebView(context);
        this.webView.setBackgroundColor(Color.BLACK);
        this.webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        WebSettings settings = this.webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);

        this.webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                return !(url.startsWith("https://www.youtube.com/")
                        || url.startsWith("https://youtube.com/")
                        || url.startsWith("https://m.youtube.com/"));
            }
        });

        this.webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customViewCallback = callback;
                if (listener != null) {
                    listener.onEnterWebCustomView(view);
                }
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) {
                    return;
                }
                customView = null;
                if (customViewCallback != null) {
                    customViewCallback.onCustomViewHidden();
                    customViewCallback = null;
                }
                if (listener != null) {
                    listener.onExitWebCustomView();
                }
            }
        });
    }

    public long getActiveVideoId() {
        return activeVideoId;
    }

    public boolean isInFullscreen() {
        return inFullscreen;
    }

    public void attachAndPlay(FrameLayout host, long videoId, String youtubeId) {
        if (host == null || youtubeId == null || youtubeId.trim().isEmpty()) {
            return;
        }
        String sanitizedId = sanitizeId(youtubeId);
        if (sanitizedId.isEmpty()) {
            return;
        }

        boolean sameVideo = (activeVideoId == videoId && sanitizedId.equals(activeYoutubeId));
        detachFromParent();
        host.addView(webView);
        currentHost = host;
        webView.onResume();

        if (!sameVideo) {
            activeVideoId = videoId;
            activeYoutubeId = sanitizedId;
            loadEmbedHtml(sanitizedId);
        }
    }

    public void moveToFullscreenSlot(FrameLayout fullscreenSlot) {
        if (fullscreenSlot == null) return;
        inFullscreen = true;
        detachFromParent();
        fullscreenSlot.addView(webView);
        webView.onResume();
    }

    public void returnFromFullscreenToHost() {
        inFullscreen = false;
        if (customView != null && customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customView = null;
            customViewCallback = null;
        }
        if (currentHost != null) {
            detachFromParent();
            currentHost.addView(webView);
            webView.onResume();
        } else {
            pauseAndStop();
        }
    }

    public void pauseAndStop() {
        if (inFullscreen) {
            return;
        }
        activeVideoId = -1L;
        activeYoutubeId = null;
        currentHost = null;
        detachFromParent();
        webView.onPause();
        webView.loadUrl("about:blank");
    }

    public void onActivityPause() {
        webView.onPause();
    }

    public void onActivityResume() {
        if (activeVideoId != -1L) {
            webView.onResume();
        }
    }

    public void destroy() {
        detachFromParent();
        webView.loadUrl("about:blank");
        webView.destroy();
    }

    private void detachFromParent() {
        if (webView.getParent() instanceof ViewGroup) {
            ((ViewGroup) webView.getParent()).removeView(webView);
        }
    }

    private void loadEmbedHtml(String youtubeId) {
        String embedUrl = "https://www.youtube.com/embed/" + youtubeId
                + "?autoplay=1&playsinline=1&rel=0&modestbranding=1&fs=1&enablejsapi=1";
        String html = "<!DOCTYPE html><html><head>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'>"
                + "<style>html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden;}"
                + "iframe{width:100%;height:100%;border:0;}</style></head><body>"
                + "<iframe src='" + embedUrl + "' "
                + "allow='autoplay; encrypted-media; picture-in-picture; fullscreen' allowfullscreen></iframe>"
                + "</body></html>";
        webView.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null);
    }

    private String sanitizeId(String raw) {
        String trimmed = raw.trim();
        if (VALID_ID_PATTERN.matcher(trimmed).matches()) {
            return trimmed;
        }
        return trimmed.replaceAll("[^a-zA-Z0-9_-]", "");
    }
}
