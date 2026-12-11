package com.example.sabkuch.ui;

import android.content.Context;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.sabkuch.R;
import com.example.sabkuch.data.SabkuchRepository;
import com.example.sabkuch.model.CommentItem;
import com.example.sabkuch.model.FeedEntry;
import com.example.sabkuch.model.VideoItem;
import com.example.sabkuch.player.YouTubePlayerController;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class VideoFeedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_LANDSCAPE = 0;
    private static final int VIEW_TYPE_PORTRAIT = 1;
    private static final int VIEW_TYPE_AD = 2;

    public interface VideoActionListener {
        void onPlayRequested(VideoItem video, FrameLayout webViewSlot, View tapOverlay);
        void onFullscreenRequested(VideoItem video, FrameLayout webViewSlot, View tapOverlay);
        void onShareRequested(VideoItem video);
        void onReportRequested(VideoItem video);
        void onSaveChanged(VideoItem video, boolean isSaved);
        void onShowToast(String message);
    }

    private final List<FeedEntry> entries = new ArrayList<>();
    private final SabkuchRepository repository;
    private final YouTubePlayerController playerController;
    private final VideoActionListener listener;
    private final Set<Long> expandedCommentsIds = new HashSet<>();

    public VideoFeedAdapter(
            SabkuchRepository repository,
            YouTubePlayerController playerController,
            VideoActionListener listener
    ) {
        this.repository = repository;
        this.playerController = playerController;
        this.listener = listener;
    }

    public void submitEntries(List<FeedEntry> newEntries) {
        entries.clear();
        if (newEntries != null) {
            entries.addAll(newEntries);
        }
        notifyDataSetChanged();
    }

    public int findPositionByVideoId(long videoId) {
        for (int i = 0; i < entries.size(); i++) {
            FeedEntry entry = entries.get(i);
            if (entry.type == FeedEntry.TYPE_VIDEO && entry.video != null && entry.video.id == videoId) {
                return i;
            }
        }
        return -1;
    }

    public FeedEntry getEntryAt(int position) {
        if (position >= 0 && position < entries.size()) {
            return entries.get(position);
        }
        return null;
    }

    @Override
    public int getItemViewType(int position) {
        FeedEntry entry = entries.get(position);
        if (entry.type == FeedEntry.TYPE_AD) {
            return VIEW_TYPE_AD;
        }
        return (entry.video != null && entry.video.isPortrait())
                ? VIEW_TYPE_PORTRAIT
                : VIEW_TYPE_LANDSCAPE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_AD) {
            View view = inflater.inflate(R.layout.item_infeed_ad, parent, false);
            return new AdViewHolder(view);
        } else if (viewType == VIEW_TYPE_PORTRAIT) {
            View view = inflater.inflate(R.layout.item_video_portrait, parent, false);
            return new VideoViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.item_video_landscape, parent, false);
            return new VideoViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (!(holder instanceof VideoViewHolder)) {
            return;
        }
        FeedEntry entry = entries.get(position);
        if (entry.video == null) {
            return;
        }
        ((VideoViewHolder) holder).bind(entry.video);
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder instanceof VideoViewHolder) {
            VideoViewHolder vh = (VideoViewHolder) holder;
            if (vh.boundVideoId == playerController.getActiveVideoId() && !playerController.isInFullscreen()) {
                playerController.pauseAndStop();
            }
            vh.tapPlayOverlay.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static class AdViewHolder extends RecyclerView.ViewHolder {
        AdViewHolder(@NonNull View itemView) {
            super(itemView);
        }
    }

    public class VideoViewHolder extends RecyclerView.ViewHolder {
        public final FrameLayout playerFrame;
        public final FrameLayout webViewSlot;
        public final View tapPlayOverlay;
        final ImageView videoThumbnail;
        final ImageButton btnFullscreen;
        final View btnLike;
        final TextView iconLike;
        final TextView labelLike;
        final View btnComment;
        final TextView labelComment;
        final View btnShare;
        final View btnSave;
        final TextView iconSave;
        final TextView labelSave;
        final View btnReport;
        final TextView videoTitle;
        final TextView videoDesc;
        final LinearLayout commentSection;
        final TextView commentsHeader;
        final EditText commentInput;
        final View btnSendComment;
        final LinearLayout commentsContainer;

        public long boundVideoId = -1L;

        VideoViewHolder(@NonNull View itemView) {
            super(itemView);
            playerFrame = itemView.findViewById(R.id.playerFrame);
            webViewSlot = itemView.findViewById(R.id.webViewSlot);
            tapPlayOverlay = itemView.findViewById(R.id.tapPlayOverlay);
            videoThumbnail = itemView.findViewById(R.id.videoThumbnail);
            btnFullscreen = itemView.findViewById(R.id.btnFullscreen);
            btnLike = itemView.findViewById(R.id.btnLike);
            iconLike = itemView.findViewById(R.id.iconLike);
            labelLike = itemView.findViewById(R.id.labelLike);
            btnComment = itemView.findViewById(R.id.btnComment);
            labelComment = itemView.findViewById(R.id.labelComment);
            btnShare = itemView.findViewById(R.id.btnShare);
            btnSave = itemView.findViewById(R.id.btnSave);
            iconSave = itemView.findViewById(R.id.iconSave);
            labelSave = itemView.findViewById(R.id.labelSave);
            btnReport = itemView.findViewById(R.id.btnReport);
            videoTitle = itemView.findViewById(R.id.videoTitle);
            videoDesc = itemView.findViewById(R.id.videoDesc);
            commentSection = itemView.findViewById(R.id.commentSection);
            commentsHeader = itemView.findViewById(R.id.commentsHeader);
            commentInput = itemView.findViewById(R.id.commentInput);
            btnSendComment = itemView.findViewById(R.id.btnSendComment);
            commentsContainer = itemView.findViewById(R.id.commentsContainer);
        }

        void bind(VideoItem video) {
            this.boundVideoId = video.id;
            Context context = itemView.getContext();

            videoTitle.setText(video.title);
            videoDesc.setText(video.desc);

            String thumbUrl = "https://img.youtube.com/vi/" + video.youtubeId + "/hqdefault.jpg";
            Glide.with(context)
                    .load(thumbUrl)
                    .centerCrop()
                    .into(videoThumbnail);

            boolean isActive = (playerController.getActiveVideoId() == video.id);
            if (isActive && !playerController.isInFullscreen()) {
                tapPlayOverlay.setVisibility(View.GONE);
                playerController.attachAndPlay(webViewSlot, video.id, video.youtubeId);
            } else {
                tapPlayOverlay.setVisibility(View.VISIBLE);
                webViewSlot.removeAllViews();
            }

            tapPlayOverlay.setOnClickListener(v -> listener.onPlayRequested(video, webViewSlot, tapPlayOverlay));
            btnFullscreen.setOnClickListener(v -> listener.onFullscreenRequested(video, webViewSlot, tapPlayOverlay));

            bindLikeState(context, video);
            bindSaveState(context, video);
            bindComments(context, video);

            btnLike.setOnClickListener(v -> {
                boolean nowLiked = repository.toggleLike(video.id);
                bindLikeState(context, video);
                if (nowLiked) {
                    listener.onShowToast(context.getString(R.string.toast_liked));
                }
            });

            btnSave.setOnClickListener(v -> {
                boolean nowSaved = repository.toggleSave(video.id);
                bindSaveState(context, video);
                listener.onShowToast(context.getString(nowSaved ? R.string.toast_saved : R.string.toast_unsaved));
                listener.onSaveChanged(video, nowSaved);
            });

            btnComment.setOnClickListener(v -> {
                if (expandedCommentsIds.contains(video.id)) {
                    expandedCommentsIds.remove(video.id);
                    commentSection.setVisibility(View.GONE);
                } else {
                    expandedCommentsIds.add(video.id);
                    commentSection.setVisibility(View.VISIBLE);
                }
            });

            btnSendComment.setOnClickListener(v -> {
                String text = commentInput.getText().toString().trim();
                if (text.isEmpty()) return;
                repository.addComment(video.id, text);
                commentInput.setText("");
                listener.onShowToast(context.getString(R.string.toast_comment_added));
                bindComments(context, video);
            });

            btnShare.setOnClickListener(v -> listener.onShareRequested(video));
            btnReport.setOnClickListener(v -> listener.onReportRequested(video));
        }

        private void bindLikeState(Context context, VideoItem video) {
            boolean isLiked = repository.isLiked(video.id);
            int count = repository.getLikeCount(video.id);
            iconLike.setText(isLiked ? "❤️" : "🤍");
            labelLike.setText(String.valueOf(count));
            labelLike.setTextColor(isLiked
                    ? ContextCompat.getColor(context, R.color.like_pink)
                    : Color.WHITE);
        }

        private void bindSaveState(Context context, VideoItem video) {
            boolean isSaved = repository.isSaved(video.id);
            iconSave.setText(isSaved ? "💾" : "🔖");
            labelSave.setTextColor(isSaved
                    ? ContextCompat.getColor(context, R.color.brand_gold)
                    : Color.WHITE);
        }

        private void bindComments(Context context, VideoItem video) {
            List<CommentItem> comments = repository.getComments(video.id);
            labelComment.setText(String.valueOf(comments.size()));
            commentsHeader.setText(context.getString(R.string.comments_header_format, comments.size()));
            commentSection.setVisibility(expandedCommentsIds.contains(video.id) ? View.VISIBLE : View.GONE);

            commentsContainer.removeAllViews();
            LayoutInflater inflater = LayoutInflater.from(context);
            int goldColor = ContextCompat.getColor(context, R.color.brand_gold);

            for (int i = 0; i < comments.size(); i++) {
                CommentItem comment = comments.get(i);
                View row = inflater.inflate(R.layout.item_comment, commentsContainer, false);
                TextView textView = row.findViewById(R.id.commentItemText);
                View deleteBtn = row.findViewById(R.id.btnDeleteComment);

                String prefix = comment.name + ": ";
                SpannableStringBuilder ssb = new SpannableStringBuilder(prefix + comment.text);
                ssb.setSpan(new ForegroundColorSpan(goldColor), 0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new StyleSpan(Typeface.BOLD), 0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                textView.setText(ssb);

                final int indexToDelete = i;
                deleteBtn.setOnClickListener(v -> {
                    repository.deleteComment(video.id, indexToDelete);
                    listener.onShowToast(context.getString(R.string.toast_comment_deleted));
                    bindComments(context, video);
                });
                commentsContainer.addView(row);
            }
        }
    }
}
