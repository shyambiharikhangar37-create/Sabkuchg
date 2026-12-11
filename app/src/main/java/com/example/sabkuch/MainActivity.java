package com.example.sabkuch;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sabkuch.data.SabkuchRepository;
import com.example.sabkuch.databinding.ActivityMainBinding;
import com.example.sabkuch.model.CategoryItem;
import com.example.sabkuch.model.CreatorStats;
import com.example.sabkuch.model.FeedEntry;
import com.example.sabkuch.model.VideoItem;
import com.example.sabkuch.player.YouTubePlayerController;
import com.example.sabkuch.ui.SearchResultAdapter;
import com.example.sabkuch.ui.ShareDialogHelper;
import com.example.sabkuch.ui.VideoFeedAdapter;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String PAGE_HOME = "home";
    private static final String PAGE_SEARCH = "search";
    private static final String PAGE_SAVED = "saved";
    private static final String PAGE_UPLOAD = "upload";
    private static final String PAGE_PROFILE = "profile";
    private static final double PLAY_THRESHOLD = 0.5;
    private static final long EXIT_DELAY_MS = 2000L;

    private ActivityMainBinding binding;
    private SabkuchRepository repository;
    private YouTubePlayerController playerController;
    private ShareDialogHelper shareDialogHelper;

    private VideoFeedAdapter homeAdapter;
    private VideoFeedAdapter savedAdapter;
    private SearchResultAdapter searchAdapter;

    private final List<VideoItem> allVideos = new ArrayList<>();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final NumberFormat hindiNumberFormat = NumberFormat.getInstance(new Locale("hi", "IN"));

    private String currentPage = PAGE_HOME;
    private String currentCategory = "all";
    private boolean isLoadingVideos = false;
    private long lastBackPressTime = 0L;
    private long manualLockVideoId = -1L;

    private Runnable syncPlaybackRunnable;
    private Runnable hideToastRunnable;

    private final List<CategoryItem> categories = Arrays.asList(
            new CategoryItem("all", "सभी"),
            new CategoryItem("song", "लोकगीत"),
            new CategoryItem("drama", "नाटक"),
            new CategoryItem("comedy", "हास्य"),
            new CategoryItem("story", "कहानी"),
            new CategoryItem("culture", "संस्कृति")
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        repository = new SabkuchRepository(this);
        shareDialogHelper = new ShareDialogHelper();
        playerController = new YouTubePlayerController(this, new YouTubePlayerController.FullscreenListener() {
            @Override
            public void onEnterWebCustomView(View view) {
                showFullscreenOverlay(view);
            }

            @Override
            public void onExitWebCustomView() {
                exitFullscreenOverlay();
            }
        });

        setupWindowInsets();
        setupBrandPulseAnimation();
        setupBottomNavigation();
        setupHomePage();
        setupSearchPage();
        setupSavedPage();
        setupUploadPage();
        setupProfilePage();
        setupFullscreenControls();
        setupBackNavigation();

        showPage(PAGE_HOME);
    }

    private void setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
            if (isLandscape || playerController.isInFullscreen()) {
                binding.mainHeader.setPadding(
                        dpToPx(12), dpToPx(6), dpToPx(12), dpToPx(6));
                binding.bottomNav.setPadding(0, dpToPx(6), 0, dpToPx(6));
            } else {
                binding.mainHeader.setPadding(
                        dpToPx(12), systemBars.top + dpToPx(6), dpToPx(12), dpToPx(6));
                binding.bottomNav.setPadding(0, dpToPx(6), 0, systemBars.bottom + dpToPx(6));
            }
            return windowInsets;
        });
    }

    private void setupBrandPulseAnimation() {
        ObjectAnimator alphaAnim = ObjectAnimator.ofFloat(binding.brandLogo, View.ALPHA, 1f, 0.78f, 1f);
        alphaAnim.setDuration(3000L);
        alphaAnim.setRepeatCount(ValueAnimator.INFINITE);
        alphaAnim.start();
    }

    private void setupBottomNavigation() {
        binding.navHome.setOnClickListener(v -> showPage(PAGE_HOME));
        binding.navSearch.setOnClickListener(v -> showPage(PAGE_SEARCH));
        binding.navSaved.setOnClickListener(v -> showPage(PAGE_SAVED));
        binding.navUpload.setOnClickListener(v -> showPage(PAGE_UPLOAD));
        binding.navProfile.setOnClickListener(v -> showPage(PAGE_PROFILE));
    }

    private void setupHomePage() {
        renderCategoryChips();

        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        binding.pageHome.homeVideoRecycler.setLayoutManager(layoutManager);

        homeAdapter = new VideoFeedAdapter(repository, playerController, createFeedActionListener(false));
        binding.pageHome.homeVideoRecycler.setAdapter(homeAdapter);

        binding.pageHome.homeSwipeRefresh.setColorSchemeColors(
                ContextCompat.getColor(this, R.color.brand_gold),
                ContextCompat.getColor(this, R.color.brand_red),
                ContextCompat.getColor(this, R.color.brand_green_light)
        );
        binding.pageHome.homeSwipeRefresh.setOnRefreshListener(this::loadVideosFromSheet);

        binding.pageHome.homeVideoRecycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy != 0) {
                    manualLockVideoId = -1L;
                    scheduleSync(200L);
                }
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    scheduleSync(150L);
                }
            }
        });
    }

    private void setupSearchPage() {
        binding.pageSearch.searchResultsRecycler.setLayoutManager(new LinearLayoutManager(this));
        searchAdapter = new SearchResultAdapter(video -> {
            currentCategory = "all";
            renderCategoryChips();
            showPage(PAGE_HOME);
            uiHandler.postDelayed(() -> scrollToVideoInHome(video.id), 250L);
        });
        binding.pageSearch.searchResultsRecycler.setAdapter(searchAdapter);

        binding.pageSearch.btnPerformSearch.setOnClickListener(v -> performSearch());
        binding.pageSearch.searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch();
                return true;
            }
            return false;
        });
        binding.pageSearch.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (s != null && s.length() > 0) {
                    performSearch();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void setupSavedPage() {
        binding.pageSaved.savedVideosRecycler.setLayoutManager(new LinearLayoutManager(this));
        savedAdapter = new VideoFeedAdapter(repository, playerController, createFeedActionListener(true));
        binding.pageSaved.savedVideosRecycler.setAdapter(savedAdapter);
    }

    private void setupUploadPage() {
        List<String> catLabels = new ArrayList<>();
        for (CategoryItem cat : categories) {
            if (!"all".equals(cat.id)) {
                catLabels.add(cat.label);
            }
        }
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                this, R.layout.item_spinner_dark, catLabels);
        catAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown_dark);
        binding.pageUpload.uploadCategorySpinner.setAdapter(catAdapter);

        List<String> ratioLabels = Arrays.asList(
                getString(R.string.ratio_landscape),
                getString(R.string.ratio_portrait)
        );
        ArrayAdapter<String> ratioAdapter = new ArrayAdapter<>(
                this, R.layout.item_spinner_dark, ratioLabels);
        ratioAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown_dark);
        binding.pageUpload.uploadAspectSpinner.setAdapter(ratioAdapter);

        binding.pageUpload.btnSubmitVideo.setOnClickListener(v -> submitVideo());
    }

    private void setupProfilePage() {
        binding.pageProfile.btnLogin.setOnClickListener(v -> toggleLogin());
        binding.pageProfile.btnLogout.setOnClickListener(v -> toggleLogin());
        binding.pageProfile.btnClaimReward.setOnClickListener(v -> claimReward());
        binding.pageProfile.btnSaveProfile.setOnClickListener(v -> saveProfile());
        binding.pageProfile.btnClearAllData.setOnClickListener(v -> confirmClearAllData());
    }

    private void setupFullscreenControls() {
        binding.btnCloseFullscreen.setOnClickListener(v -> exitFullscreenOverlay());
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (binding.fullscreenContainer.getVisibility() == View.VISIBLE) {
                    exitFullscreenOverlay();
                    return;
                }
                if (shareDialogHelper.isShowing()) {
                    shareDialogHelper.dismiss();
                    return;
                }
                if (!PAGE_HOME.equals(currentPage)) {
                    showPage(PAGE_HOME);
                    return;
                }
                long now = System.currentTimeMillis();
                if (lastBackPressTime > 0 && (now - lastBackPressTime) < EXIT_DELAY_MS) {
                    showToast(getString(R.string.toast_goodbye));
                    uiHandler.postDelayed(() -> finish(), 400L);
                } else {
                    lastBackPressTime = now;
                    showToast(getString(R.string.toast_back_exit_warning));
                }
            }
        });
    }

    private VideoFeedAdapter.VideoActionListener createFeedActionListener(boolean isSavedFeed) {
        return new VideoFeedAdapter.VideoActionListener() {
            @Override
            public void onPlayRequested(VideoItem video, FrameLayout webViewSlot, View tapOverlay) {
                manualLockVideoId = video.id;
                resetOtherOverlays(isSavedFeed
                        ? binding.pageSaved.savedVideosRecycler
                        : binding.pageHome.homeVideoRecycler, video.id);
                tapOverlay.setVisibility(View.GONE);
                playerController.attachAndPlay(webViewSlot, video.id, video.youtubeId);
            }

            @Override
            public void onFullscreenRequested(VideoItem video, FrameLayout webViewSlot, View tapOverlay) {
                manualLockVideoId = video.id;
                tapOverlay.setVisibility(View.GONE);
                playerController.attachAndPlay(webViewSlot, video.id, video.youtubeId);
                enterFullscreenForActivePlayer();
            }

            @Override
            public void onShareRequested(VideoItem video) {
                shareDialogHelper.showShareDialog(MainActivity.this, video, MainActivity.this::showToast);
            }

            @Override
            public void onReportRequested(VideoItem video) {
                showReportDialog(video);
            }

            @Override
            public void onSaveChanged(VideoItem video, boolean isSaved) {
                if (PAGE_SAVED.equals(currentPage)) {
                    refreshSavedTab();
                }
            }

            @Override
            public void onShowToast(String message) {
                showToast(message);
            }
        };
    }

    private void renderCategoryChips() {
        LinearLayout container = binding.pageHome.categoriesContainer;
        container.removeAllViews();

        for (CategoryItem cat : categories) {
            TextView chip = new TextView(this);
            chip.setText(cat.label);
            chip.setTextSize(13f);
            chip.setTextColor(Color.WHITE);
            chip.setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(8));
            chip.setMinimumHeight(dpToPx(36));

            boolean active = cat.id.equals(currentCategory);
            chip.setBackgroundResource(active
                    ? R.drawable.bg_category_chip_active
                    : R.drawable.bg_category_chip_inactive);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd(dpToPx(10));
            chip.setLayoutParams(lp);

            chip.setOnClickListener(v -> {
                currentCategory = cat.id;
                renderCategoryChips();
                refreshHomeFeed();
            });
            container.addView(chip);
        }
    }

    private void loadVideosFromSheet() {
        if (isLoadingVideos) return;
        isLoadingVideos = true;
        showToast(getString(R.string.toast_loading_videos));

        repository.loadVideos((videos, fromNetworkSuccess) -> {
            isLoadingVideos = false;
            binding.pageHome.homeSwipeRefresh.setRefreshing(false);
            allVideos.clear();
            allVideos.addAll(videos);
            if (!fromNetworkSuccess) {
                showToast(getString(R.string.toast_load_error_local));
            }
            refreshHomeFeed();
            if (PAGE_SAVED.equals(currentPage)) {
                refreshSavedTab();
            }
        });
    }

    private void refreshHomeFeed() {
        playerController.pauseAndStop();
        manualLockVideoId = -1L;

        List<VideoItem> filtered = new ArrayList<>();
        for (VideoItem v : allVideos) {
            if ("all".equals(currentCategory) || currentCategory.equals(v.category)) {
                filtered.add(v);
            }
        }

        List<FeedEntry> feedEntries = new ArrayList<>();
        for (int i = 0; i < filtered.size(); i++) {
            feedEntries.add(FeedEntry.forVideo(filtered.get(i)));
            if ((i + 1) % 2 == 0 && i != filtered.size() - 1) {
                feedEntries.add(FeedEntry.forAd());
            }
        }

        homeAdapter.submitEntries(feedEntries);
        binding.pageHome.homeEmptyText.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        scheduleSync(250L);
    }

    private void refreshSavedTab() {
        playerController.pauseAndStop();
        List<FeedEntry> savedEntries = new ArrayList<>();
        for (VideoItem v : allVideos) {
            if (repository.isSaved(v.id)) {
                savedEntries.add(FeedEntry.forVideo(v));
            }
        }
        savedAdapter.submitEntries(savedEntries);
        binding.pageSaved.savedEmptyText.setVisibility(savedEntries.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showPage(String page) {
        currentPage = page;
        updateBottomNavStyles(page);

        binding.pageHome.getRoot().setVisibility(PAGE_HOME.equals(page) ? View.VISIBLE : View.GONE);
        binding.pageSearch.getRoot().setVisibility(PAGE_SEARCH.equals(page) ? View.VISIBLE : View.GONE);
        binding.pageSaved.getRoot().setVisibility(PAGE_SAVED.equals(page) ? View.VISIBLE : View.GONE);
        binding.pageUpload.getRoot().setVisibility(PAGE_UPLOAD.equals(page) ? View.VISIBLE : View.GONE);
        binding.pageProfile.getRoot().setVisibility(PAGE_PROFILE.equals(page) ? View.VISIBLE : View.GONE);

        if (PAGE_HOME.equals(page)) {
            if (allVideos.isEmpty() && !isLoadingVideos) {
                loadVideosFromSheet();
            } else {
                refreshHomeFeed();
            }
        } else if (PAGE_SEARCH.equals(page)) {
            playerController.pauseAndStop();
            binding.pageSearch.searchInput.requestFocus();
        } else if (PAGE_SAVED.equals(page)) {
            playerController.pauseAndStop();
            refreshSavedTab();
        } else if (PAGE_UPLOAD.equals(page)) {
            playerController.pauseAndStop();
            if (!repository.hasUserNameSet()) {
                promptForUserName(null);
            }
        } else if (PAGE_PROFILE.equals(page)) {
            playerController.pauseAndStop();
            loadProfilePage();
        }
    }

    private void updateBottomNavStyles(String activePage) {
        int activeColor = ContextCompat.getColor(this, R.color.brand_gold);
        int inactiveColor = ContextCompat.getColor(this, R.color.text_secondary);

        binding.navHomeLabel.setTextColor(PAGE_HOME.equals(activePage) ? activeColor : inactiveColor);
        binding.navSearchLabel.setTextColor(PAGE_SEARCH.equals(activePage) ? activeColor : inactiveColor);
        binding.navSavedLabel.setTextColor(PAGE_SAVED.equals(activePage) ? activeColor : inactiveColor);
        binding.navUploadLabel.setTextColor(PAGE_UPLOAD.equals(activePage) ? activeColor : inactiveColor);
        binding.navProfileLabel.setTextColor(PAGE_PROFILE.equals(activePage) ? activeColor : inactiveColor);
    }

    private void performSearch() {
        String query = binding.pageSearch.searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            searchAdapter.submitList(new ArrayList<>());
            binding.pageSearch.searchStatusText.setText(R.string.search_prompt);
            binding.pageSearch.searchStatusText.setVisibility(View.VISIBLE);
            return;
        }

        List<VideoItem> matched = new ArrayList<>();
        for (VideoItem v : allVideos) {
            if (v.title.toLowerCase(Locale.ROOT).contains(query)
                    || v.desc.toLowerCase(Locale.ROOT).contains(query)
                    || v.category.toLowerCase(Locale.ROOT).contains(query)
                    || CategoryItem.getDisplayName(v.category).toLowerCase(Locale.ROOT).contains(query)) {
                matched.add(v);
            }
        }

        searchAdapter.submitList(matched);
        if (matched.isEmpty()) {
            binding.pageSearch.searchStatusText.setText(R.string.search_no_results);
            binding.pageSearch.searchStatusText.setVisibility(View.VISIBLE);
        } else {
            binding.pageSearch.searchStatusText.setVisibility(View.GONE);
        }
    }

    private void scrollToVideoInHome(long videoId) {
        int pos = homeAdapter.findPositionByVideoId(videoId);
        if (pos >= 0) {
            binding.pageHome.homeVideoRecycler.smoothScrollToPosition(pos);
            manualLockVideoId = videoId;
            scheduleSync(400L);
        }
    }

    private void submitVideo() {
        String title = binding.pageUpload.uploadTitleInput.getText().toString().trim();
        String rawYoutube = binding.pageUpload.uploadYoutubeInput.getText().toString().trim();
        if (title.isEmpty() || rawYoutube.isEmpty()) {
            showToast(getString(R.string.toast_upload_missing));
            return;
        }

        String cleanId = SabkuchRepository.extractYouTubeId(rawYoutube);
        int catIdx = binding.pageUpload.uploadCategorySpinner.getSelectedItemPosition();
        String[] catIds = {"song", "drama", "comedy", "story", "culture"};
        String categoryId = (catIdx >= 0 && catIdx < catIds.length) ? catIds[catIdx] : "song";

        int ratioIdx = binding.pageUpload.uploadAspectSpinner.getSelectedItemPosition();
        String aspectRatio = (ratioIdx == 1) ? "9:16" : "16:9";

        VideoItem newVideo = new VideoItem(
                System.currentTimeMillis(),
                title,
                getString(R.string.user_added_desc),
                categoryId,
                cleanId,
                aspectRatio
        );
        repository.addLocalVideo(newVideo);
        allVideos.add(0, newVideo);

        binding.pageUpload.uploadTitleInput.setText("");
        binding.pageUpload.uploadYoutubeInput.setText("");
        showToast(getString(R.string.toast_upload_success));

        uiHandler.postDelayed(() -> {
            currentCategory = "all";
            renderCategoryChips();
            showPage(PAGE_HOME);
        }, 700L);
    }

    private void showReportDialog(VideoItem video) {
        EditText input = new EditText(this);
        input.setHint("जैसे: अनुचित सामग्री, स्पैम, कॉपीराइट, आदि");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        int pad = dpToPx(16);
        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setPadding(pad, dpToPx(8), pad, 0);
        wrapper.addView(input);

        new AlertDialog.Builder(this, R.style.SabkuchDialogTheme)
                .setTitle("🚩 रिपोर्ट: " + video.title)
                .setMessage("इस वीडियो की रिपोर्ट क्यों करना चाहते हैं?\nकारण लिखें:")
                .setView(wrapper)
                .setPositiveButton("रिपोर्ट करें", (dialog, which) -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) {
                        showToast(getString(R.string.toast_report_empty));
                    } else {
                        repository.addReport(video, reason);
                        showToast(getString(R.string.toast_report_saved));
                    }
                })
                .setNegativeButton(R.string.btn_close, null)
                .show();
    }

    private void toggleLogin() {
        if (repository.isLoggedIn()) {
            repository.setLoggedIn(false);
            showToast(getString(R.string.toast_logout_success));
            loadProfilePage();
        } else {
            promptForUserName(name -> {
                repository.setUserName(name.isEmpty() ? getString(R.string.default_guest_name) : name);
                repository.setLoggedIn(true);
                showToast(getString(R.string.toast_login_success));
                loadProfilePage();
            });
        }
    }

    private interface NameCallback {
        void onNameEntered(String name);
    }

    private void promptForUserName(NameCallback callback) {
        EditText input = new EditText(this);
        input.setHint("अपना नाम दर्ज करें");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setPadding(dpToPx(16), dpToPx(8), dpToPx(16), 0);
        wrapper.addView(input);

        new AlertDialog.Builder(this, R.style.SabkuchDialogTheme)
                .setTitle("अपना नाम दर्ज करें")
                .setMessage("यह आपकी प्रोफ़ाइल और रिपोर्ट ID के रूप में उपयोग होगा।")
                .setView(wrapper)
                .setPositiveButton("सहेजें", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (callback != null) {
                        callback.onNameEntered(name);
                    } else if (!name.isEmpty()) {
                        repository.setUserName(name);
                    }
                })
                .setNegativeButton(R.string.btn_close, null)
                .show();
    }

    private void loadProfilePage() {
        boolean loggedIn = repository.isLoggedIn();
        String name = repository.getUserName();

        binding.pageProfile.profileNameText.setText(name);
        binding.pageProfile.profileNameInput.setText("अतिथि".equals(name) ? "" : name);
        binding.pageProfile.profileAddressInput.setText(repository.getAddress(name));

        binding.pageProfile.btnLogin.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        binding.pageProfile.btnLogout.setVisibility(loggedIn ? View.VISIBLE : View.GONE);

        updateRewardDashboard();
    }

    private void updateRewardDashboard() {
        CreatorStats stats = repository.getCreatorStats();

        int followersPct = (int) Math.min(100, (stats.followers * 100f) / CreatorStats.TARGET_FOLLOWERS);
        int viewsPct = (int) Math.min(100, (stats.views * 100f) / CreatorStats.TARGET_VIEWS);
        int watchtimePct = (int) Math.min(100, (stats.watchtime * 100f) / CreatorStats.TARGET_WATCHTIME);

        ProgressBar fBar = binding.pageProfile.followersProgressBar;
        ProgressBar vBar = binding.pageProfile.viewsProgressBar;
        ProgressBar wBar = binding.pageProfile.watchtimeProgressBar;
        fBar.setProgress(followersPct);
        vBar.setProgress(viewsPct);
        wBar.setProgress(watchtimePct);

        if (followersPct >= 100) fBar.setProgressDrawable(ContextCompat.getDrawable(this, R.drawable.progress_followers));
        if (viewsPct >= 100) vBar.setProgressDrawable(ContextCompat.getDrawable(this, R.drawable.progress_followers));
        if (watchtimePct >= 100) wBar.setProgressDrawable(ContextCompat.getDrawable(this, R.drawable.progress_followers));

        binding.pageProfile.followersValueText.setText(String.format("%s / %s",
                hindiNumberFormat.format(stats.followers),
                hindiNumberFormat.format(CreatorStats.TARGET_FOLLOWERS)));
        binding.pageProfile.viewsValueText.setText(String.format("%s / %s",
                hindiNumberFormat.format(stats.views),
                hindiNumberFormat.format(CreatorStats.TARGET_VIEWS)));
        binding.pageProfile.watchtimeValueText.setText(String.format("%s / %s",
                hindiNumberFormat.format(stats.watchtime),
                hindiNumberFormat.format(CreatorStats.TARGET_WATCHTIME)));

        if (stats.foundingNumber > 0 && stats.foundingNumber <= CreatorStats.FOUNDING_CREATOR_LIMIT) {
            binding.pageProfile.foundingBadgeText.setVisibility(View.VISIBLE);
            binding.pageProfile.foundingBadgeText.setText(
                    getString(R.string.founding_badge_format, stats.foundingNumber));
        } else {
            binding.pageProfile.foundingBadgeText.setVisibility(View.GONE);
        }

        // Format Trust Guarantee with bold green prefix
        String prefix = getString(R.string.trust_guarantee_prefix);
        String body = getString(R.string.trust_guarantee_body);
        SpannableStringBuilder trustSsb = new SpannableStringBuilder(prefix + body);
        trustSsb.setSpan(new ForegroundColorSpan(ContextCompat.getColor(this, R.color.brand_green_light)),
                0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        trustSsb.setSpan(new StyleSpan(Typeface.BOLD),
                0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        binding.pageProfile.trustTrackerText.setText(trustSsb);

        TextView statusEl = binding.pageProfile.rewardStatusText;
        androidx.appcompat.widget.AppCompatButton claimBtn = binding.pageProfile.btnClaimReward;
        boolean allTargetsMet = followersPct >= 100 && viewsPct >= 100 && watchtimePct >= 100;

        if ("reward_dispatched".equals(stats.payoutStatus)) {
            statusEl.setBackgroundResource(R.drawable.bg_status_dispatched);
            statusEl.setTextColor(ContextCompat.getColor(this, R.color.brand_green_light));
            statusEl.setText("✅ रिवॉर्ड भेज दिया गया!\nभेजा गया: " + stats.claimedAt);
            claimBtn.setEnabled(false);
            claimBtn.setAlpha(0.55f);
            claimBtn.setText(R.string.claim_btn_dispatched);
        } else if ("eligible_processing".equals(stats.payoutStatus)) {
            statusEl.setBackgroundResource(R.drawable.bg_status_processing);
            statusEl.setTextColor(ContextCompat.getColor(this, R.color.brand_gold));
            statusEl.setText("📦 रिवॉर्ड प्रोसेसिंग में है\nअनुमानित समय: 30-45 दिन");
            claimBtn.setEnabled(false);
            claimBtn.setAlpha(0.55f);
            claimBtn.setText(R.string.claim_btn_processing);
        } else if (allTargetsMet) {
            statusEl.setBackgroundResource(R.drawable.bg_status_processing);
            statusEl.setTextColor(ContextCompat.getColor(this, R.color.brand_gold));
            statusEl.setText("🎉 बधाई! आप मानदंड पूरा कर चुके हैं!\nअब रिवॉर्ड क्लेम करें");
            claimBtn.setEnabled(true);
            claimBtn.setAlpha(1f);
            claimBtn.setText(R.string.claim_btn_ready);
        } else {
            statusEl.setBackgroundResource(R.drawable.bg_status_box);
            statusEl.setTextColor(ContextCompat.getColor(this, R.color.status_not_eligible_text));
            List<String> remaining = new ArrayList<>();
            if (followersPct < 100) {
                remaining.add(hindiNumberFormat.format(CreatorStats.TARGET_FOLLOWERS - stats.followers) + " फॉलोअर्स");
            }
            if (viewsPct < 100) {
                remaining.add(hindiNumberFormat.format(CreatorStats.TARGET_VIEWS - stats.views) + " व्यूज़");
            }
            if (watchtimePct < 100) {
                remaining.add(hindiNumberFormat.format(CreatorStats.TARGET_WATCHTIME - stats.watchtime) + " घंटे");
            }
            String joined = String.join(", ", remaining);
            statusEl.setText("⏳ बाकी: " + joined + "\nमानदंड पूरे करें और मोनेटाइजेशन अनलॉक करें");
            claimBtn.setEnabled(false);
            claimBtn.setAlpha(0.55f);
            claimBtn.setText(R.string.claim_btn_locked);
        }
    }

    private void claimReward() {
        CreatorStats stats = repository.getCreatorStats();
        String address = repository.getAddress(stats.userName);
        if (address.trim().isEmpty()) {
            showToast(getString(R.string.toast_address_required));
            return;
        }
        new AlertDialog.Builder(this, R.style.SabkuchDialogTheme)
                .setTitle("🎁 रिवॉर्ड क्लेम करें")
                .setMessage("क्या आप रिवॉर्ड क्लेम करना चाहते हैं?\n\nनाम: " + stats.userName
                        + "\nपता: " + address + "\n\nआपका रिवॉर्ड 30-45 दिनों में भेजा जाएगा।")
                .setPositiveButton("क्लेम करें", (d, w) -> {
                    repository.claimReward(stats);
                    showToast(getString(R.string.toast_reward_claimed));
                    updateRewardDashboard();
                })
                .setNegativeButton(R.string.btn_close, null)
                .show();
    }

    private void saveProfile() {
        String name = binding.pageProfile.profileNameInput.getText().toString().trim();
        String address = binding.pageProfile.profileAddressInput.getText().toString().trim();
        if (name.isEmpty()) {
            showToast(getString(R.string.toast_name_empty));
            return;
        }
        repository.setUserName(name);
        binding.pageProfile.profileNameText.setText(name);
        if (!address.isEmpty()) {
            repository.setAddress(name, address);
        }
        showToast(getString(R.string.toast_profile_updated));
        updateRewardDashboard();
    }

    private void confirmClearAllData() {
        new AlertDialog.Builder(this, R.style.SabkuchDialogTheme)
                .setTitle("⚠️ सभी डेटा साफ़ करें")
                .setMessage("क्या आप वाकई सभी लाइक, कमेंट, रिपोर्ट्स, सेव किए गए वीडियो और सेटिंग्स साफ़ करना चाहते हैं?")
                .setPositiveButton("साफ़ करें", (d, w) -> {
                    repository.clearAllData();
                    allVideos.clear();
                    showToast(getString(R.string.toast_data_cleared));
                    loadProfilePage();
                    loadVideosFromSheet();
                })
                .setNegativeButton(R.string.btn_close, null)
                .show();
    }

    private void scheduleSync(long delayMs) {
        if (syncPlaybackRunnable != null) {
            uiHandler.removeCallbacks(syncPlaybackRunnable);
        }
        syncPlaybackRunnable = this::syncMostVisiblePlayback;
        uiHandler.postDelayed(syncPlaybackRunnable, delayMs);
    }

    private void syncMostVisiblePlayback() {
        if (!PAGE_HOME.equals(currentPage) || playerController.isInFullscreen()) {
            return;
        }
        RecyclerView recyclerView = binding.pageHome.homeVideoRecycler;
        if (!(recyclerView.getLayoutManager() instanceof LinearLayoutManager)) {
            return;
        }

        int bestPos = -1;
        double bestScore = -Double.MAX_VALUE;
        int recyclerHeight = recyclerView.getHeight();
        if (recyclerHeight <= 0) return;

        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            View child = recyclerView.getChildAt(i);
            RecyclerView.ViewHolder vh = recyclerView.getChildViewHolder(child);
            if (!(vh instanceof VideoFeedAdapter.VideoViewHolder)) continue;

            VideoFeedAdapter.VideoViewHolder videoVh = (VideoFeedAdapter.VideoViewHolder) vh;
            int top = child.getTop();
            int bottom = child.getBottom();
            int visTop = Math.max(top, 0);
            int visBot = Math.min(bottom, recyclerHeight);
            int visH = visBot - visTop;
            int totalH = child.getHeight();
            if (visH <= 0 || totalH <= 0) continue;

            double ratio = (double) visH / totalH;
            if (manualLockVideoId == videoVh.boundVideoId && ratio >= 0.3) {
                bestPos = vh.getBindingAdapterPosition();
                break;
            }
            if (ratio < PLAY_THRESHOLD) continue;

            double centerDist = Math.abs(((visTop + visBot) / 2.0) - (recyclerHeight / 2.0));
            double score = ratio * 2000.0 - centerDist;
            if (score > bestScore) {
                bestScore = score;
                bestPos = vh.getBindingAdapterPosition();
            }
        }

        if (bestPos < 0) {
            return;
        }
        FeedEntry entry = homeAdapter.getEntryAt(bestPos);
        if (entry == null || entry.video == null) {
            return;
        }
        if (playerController.getActiveVideoId() == entry.video.id) {
            return;
        }

        RecyclerView.ViewHolder targetVh = recyclerView.findViewHolderForAdapterPosition(bestPos);
        if (targetVh instanceof VideoFeedAdapter.VideoViewHolder) {
            VideoFeedAdapter.VideoViewHolder videoVh = (VideoFeedAdapter.VideoViewHolder) targetVh;
            resetOtherOverlays(recyclerView, entry.video.id);
            videoVh.tapPlayOverlay.setVisibility(View.GONE);
            playerController.attachAndPlay(videoVh.webViewSlot, entry.video.id, entry.video.youtubeId);
        }
    }

    private void resetOtherOverlays(RecyclerView recyclerView, long activeId) {
        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            RecyclerView.ViewHolder vh = recyclerView.getChildViewHolder(recyclerView.getChildAt(i));
            if (vh instanceof VideoFeedAdapter.VideoViewHolder) {
                VideoFeedAdapter.VideoViewHolder videoVh = (VideoFeedAdapter.VideoViewHolder) vh;
                if (videoVh.boundVideoId != activeId) {
                    videoVh.tapPlayOverlay.setVisibility(View.VISIBLE);
                }
            }
        }
    }

    private void enterFullscreenForActivePlayer() {
        binding.fullscreenVideoSlot.removeAllViews();
        binding.fullscreenContainer.setVisibility(View.VISIBLE);
        binding.btnCloseFullscreen.setVisibility(View.VISIBLE);
        playerController.moveToFullscreenSlot(binding.fullscreenVideoSlot);
        setSystemBarsHidden(true);
    }

    private void showFullscreenOverlay(View customView) {
        binding.fullscreenVideoSlot.removeAllViews();
        binding.fullscreenVideoSlot.addView(customView);
        binding.fullscreenContainer.setVisibility(View.VISIBLE);
        binding.btnCloseFullscreen.setVisibility(View.VISIBLE);
        setSystemBarsHidden(true);
    }

    private void exitFullscreenOverlay() {
        binding.fullscreenVideoSlot.removeAllViews();
        binding.fullscreenContainer.setVisibility(View.GONE);
        playerController.returnFromFullscreenToHost();
        setSystemBarsHidden(getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE);
    }

    private void setSystemBarsHidden(boolean hidden) {
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (hidden) {
            controller.hide(WindowInsetsCompat.Type.systemBars());
            controller.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars());
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean isLandscape = (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE);
        int chromeVisibility = isLandscape ? View.GONE : View.VISIBLE;

        binding.mainHeader.setVisibility(chromeVisibility);
        binding.topAdContainer.setVisibility(chromeVisibility);
        binding.topAdDivider.setVisibility(chromeVisibility);
        binding.pageHome.categoriesScroll.setVisibility(chromeVisibility);
        binding.bottomNav.setVisibility(chromeVisibility);

        setSystemBarsHidden(isLandscape || playerController.isInFullscreen());
        ViewCompat.requestApplyInsets(binding.getRoot());
        scheduleSync(300L);
    }

    private void showToast(String message) {
        if (hideToastRunnable != null) {
            uiHandler.removeCallbacks(hideToastRunnable);
        }
        binding.toastBanner.setText(message);
        binding.toastBanner.setVisibility(View.VISIBLE);
        hideToastRunnable = () -> binding.toastBanner.setVisibility(View.GONE);
        uiHandler.postDelayed(hideToastRunnable, 2200L);
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onPause() {
        super.onPause();
        playerController.onActivityPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        playerController.onActivityResume();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiHandler.removeCallbacksAndMessages(null);
        shareDialogHelper.dismiss();
        playerController.destroy();
        repository.shutdown();
    }
}
