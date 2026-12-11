package com.example.sabkuch.ui;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import com.example.sabkuch.R;
import com.example.sabkuch.model.VideoItem;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class ShareDialogHelper {

    public interface ToastCallback {
        void onShowToast(String message);
    }

    private Dialog activeDialog;

    public boolean isShowing() {
        return activeDialog != null && activeDialog.isShowing();
    }

    public void dismiss() {
        if (activeDialog != null && activeDialog.isShowing()) {
            activeDialog.dismiss();
        }
        activeDialog = null;
    }

    public void showShareDialog(Context context, VideoItem video, ToastCallback toastCallback) {
        dismiss();
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_share, null);
        dialog.setContentView(view);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        String shareUrl = "https://youtu.be/" + video.youtubeId;
        String shareText = video.title + " - सबकुछ पर देखें";
        String encodedUrl = urlEncode(shareUrl);
        String encodedText = urlEncode(shareText);

        view.findViewById(R.id.shareWhatsapp).setOnClickListener(v -> {
            openExternalUrl(context, "https://wa.me/?text=" + encodedText + "%20" + encodedUrl, toastCallback);
            dismiss();
        });
        view.findViewById(R.id.shareFacebook).setOnClickListener(v -> {
            openExternalUrl(context, "https://www.facebook.com/sharer/sharer.php?u=" + encodedUrl, toastCallback);
            dismiss();
        });
        view.findViewById(R.id.shareTwitter).setOnClickListener(v -> {
            openExternalUrl(context, "https://twitter.com/intent/tweet?text=" + encodedText + "&url=" + encodedUrl, toastCallback);
            dismiss();
        });
        view.findViewById(R.id.shareTelegram).setOnClickListener(v -> {
            openExternalUrl(context, "https://t.me/share/url?url=" + encodedUrl + "&text=" + encodedText, toastCallback);
            dismiss();
        });
        view.findViewById(R.id.shareCopy).setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("Sabkuch Video Link", shareUrl));
                toastCallback.onShowToast(context.getString(R.string.toast_link_copied));
            }
            dismiss();
        });
        view.findViewById(R.id.shareMore).setOnClickListener(v -> {
            try {
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_SUBJECT, shareText);
                shareIntent.putExtra(Intent.EXTRA_TEXT, shareText + "\n" + shareUrl);
                context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.action_share)));
            } catch (Exception e) {
                toastCallback.onShowToast(context.getString(R.string.toast_share_unavailable));
            }
            dismiss();
        });
        view.findViewById(R.id.btnCloseShareModal).setOnClickListener(v -> dismiss());

        activeDialog = dialog;
        dialog.show();
    }

    private void openExternalUrl(Context context, String url, ToastCallback toastCallback) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            context.startActivity(intent);
        } catch (Exception e) {
            toastCallback.onShowToast(context.getString(R.string.toast_share_unavailable));
        }
    }

    private String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            return value;
        }
    }
}
