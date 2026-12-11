package com.example.sabkuch.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.example.sabkuch.model.CommentItem;
import com.example.sabkuch.model.CreatorStats;
import com.example.sabkuch.model.VideoItem;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SabkuchRepository {
    public static final String SHEET_URL =
            "https://docs.google.com/spreadsheets/d/1EoTOSqfvan9yeUGw05eTssOFVW67vsuPUB0ayhG-YEg/export?format=csv&gid=0";

    private static final String PREFS_NAME = "sabkuch_prefs";
    private static final String KEY_LOCAL_VIDEOS = "localVideos";
    private static final String KEY_REPORTED_VIDEOS = "reportedVideos";
    private static final String KEY_USER_NAME = "userName";
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_TOTAL_FOUNDING = "totalFoundingCreators";

    private final SharedPreferences prefs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface VideosCallback {
        void onResult(List<VideoItem> videos, boolean fromNetworkSuccess);
    }

    public SabkuchRepository(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (!prefs.contains(KEY_USER_NAME)) {
            prefs.edit().putString(KEY_USER_NAME, "उपयोगकर्ता").apply();
        }
    }

    public void loadVideos(VideosCallback callback) {
        executor.execute(() -> {
            List<VideoItem> sheetVideos = new ArrayList<>();
            boolean success = false;
            try {
                String csvText = fetchWithRedirects(SHEET_URL, 5);
                if (csvText != null && !csvText.isEmpty()) {
                    sheetVideos = CsvParser.parseCSV(csvText);
                    success = true;
                }
            } catch (Exception ignored) {
                success = false;
            }

            List<VideoItem> combined = new ArrayList<>(getLocalVideos());
            combined.addAll(sheetVideos);
            boolean finalSuccess = success;
            mainHandler.post(() -> callback.onResult(combined, finalSuccess));
        });
    }

    private String fetchWithRedirects(String urlString, int maxRedirects) throws Exception {
        String currentUrl = urlString;
        for (int i = 0; i < maxRedirects; i++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(currentUrl).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("User-Agent", "SabkuchAndroid/1.0");
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307 || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.isEmpty()) {
                    break;
                }
                currentUrl = location;
                continue;
            }
            if (code >= 200 && code < 300) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append('\n');
                    }
                }
                conn.disconnect();
                return sb.toString();
            }
            conn.disconnect();
            return null;
        }
        return null;
    }

    public List<VideoItem> getLocalVideos() {
        List<VideoItem> list = new ArrayList<>();
        String json = prefs.getString(KEY_LOCAL_VIDEOS, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                list.add(new VideoItem(
                        obj.optLong("id", System.currentTimeMillis()),
                        obj.optString("title", "अज्ञात शीर्षक"),
                        obj.optString("desc", "उपयोगकर्ता द्वारा जोड़ा गया"),
                        obj.optString("category", "song"),
                        obj.optString("youtubeId", ""),
                        obj.optString("aspectRatio", "16:9")
                ));
            }
        } catch (JSONException ignored) {
        }
        return list;
    }

    public void addLocalVideo(VideoItem video) {
        List<VideoItem> current = getLocalVideos();
        current.add(0, video);
        JSONArray array = new JSONArray();
        for (VideoItem item : current) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("id", item.id);
                obj.put("title", item.title);
                obj.put("desc", item.desc);
                obj.put("category", item.category);
                obj.put("youtubeId", item.youtubeId);
                obj.put("aspectRatio", item.aspectRatio);
                array.put(obj);
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_LOCAL_VIDEOS, array.toString()).apply();
    }

    public static String extractYouTubeId(String rawInput) {
        if (rawInput == null) return "";
        String cleanId = rawInput.trim();
        if (cleanId.contains("v=")) {
            cleanId = cleanId.split("v=")[1].split("&")[0];
        } else if (cleanId.contains("youtu.be/")) {
            cleanId = cleanId.split("youtu\\.be/")[1].split("\\?")[0];
        } else if (cleanId.contains("shorts/")) {
            cleanId = cleanId.split("shorts/")[1].split("\\?")[0];
        } else if (cleanId.contains("embed/")) {
            cleanId = cleanId.split("embed/")[1].split("\\?")[0];
        }
        if (cleanId.contains("/")) {
            cleanId = cleanId.split("/")[0];
        }
        return cleanId.trim();
    }

    public int getLikeCount(long videoId) {
        return prefs.getInt("like_" + videoId, 0);
    }

    public boolean isLiked(long videoId) {
        return prefs.getBoolean("liked_" + videoId, false);
    }

    public boolean toggleLike(long videoId) {
        boolean currentlyLiked = isLiked(videoId);
        int count = getLikeCount(videoId);
        SharedPreferences.Editor editor = prefs.edit();
        if (currentlyLiked) {
            editor.remove("liked_" + videoId);
            count = Math.max(0, count - 1);
        } else {
            editor.putBoolean("liked_" + videoId, true);
            count++;
        }
        editor.putInt("like_" + videoId, count);
        editor.apply();
        return !currentlyLiked;
    }

    public boolean isSaved(long videoId) {
        return prefs.getBoolean("saved_" + videoId, false);
    }

    public boolean toggleSave(long videoId) {
        boolean currentlySaved = isSaved(videoId);
        SharedPreferences.Editor editor = prefs.edit();
        if (currentlySaved) {
            editor.remove("saved_" + videoId);
        } else {
            editor.putBoolean("saved_" + videoId, true);
        }
        editor.apply();
        return !currentlySaved;
    }

    public List<CommentItem> getComments(long videoId) {
        List<CommentItem> list = new ArrayList<>();
        String json = prefs.getString("comments_" + videoId, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                list.add(new CommentItem(
                        obj.optString("name", "अतिथि"),
                        obj.optString("text", ""),
                        obj.optLong("time", 0L)
                ));
            }
        } catch (JSONException ignored) {
        }
        return list;
    }

    public void addComment(long videoId, String text) {
        List<CommentItem> comments = getComments(videoId);
        String name = getUserName();
        comments.add(0, new CommentItem(name, text, System.currentTimeMillis()));
        saveComments(videoId, comments);
    }

    public void deleteComment(long videoId, int index) {
        List<CommentItem> comments = getComments(videoId);
        if (index >= 0 && index < comments.size()) {
            comments.remove(index);
            saveComments(videoId, comments);
        }
    }

    private void saveComments(long videoId, List<CommentItem> comments) {
        JSONArray array = new JSONArray();
        for (CommentItem c : comments) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("name", c.name);
                obj.put("text", c.text);
                obj.put("time", c.time);
                array.put(obj);
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString("comments_" + videoId, array.toString()).apply();
    }

    public void addReport(VideoItem video, String reason) {
        String json = prefs.getString(KEY_REPORTED_VIDEOS, "[]");
        try {
            JSONArray array = new JSONArray(json);
            JSONObject report = new JSONObject();
            report.put("id", video.id);
            report.put("title", video.title);
            report.put("reporter", getUserName());
            report.put("reason", reason.trim());
            report.put("time", DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM, DateFormat.SHORT, new Locale("hi", "IN")).format(new Date()));
            array.put(report);
            prefs.edit().putString(KEY_REPORTED_VIDEOS, array.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public String getUserName() {
        String name = prefs.getString(KEY_USER_NAME, "अतिथि");
        return (name == null || name.trim().isEmpty()) ? "अतिथि" : name;
    }

    public boolean hasUserNameSet() {
        String name = prefs.getString(KEY_USER_NAME, "");
        return name != null && !name.trim().isEmpty();
    }

    public void setUserName(String name) {
        prefs.edit().putString(KEY_USER_NAME, name.trim()).apply();
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    public void setLoggedIn(boolean loggedIn) {
        prefs.edit().putBoolean(KEY_IS_LOGGED_IN, loggedIn).apply();
    }

    public String getAddress(String userName) {
        return prefs.getString("address_" + userName, "");
    }

    public void setAddress(String userName, String address) {
        prefs.edit().putString("address_" + userName, address).apply();
    }

    public CreatorStats getCreatorStats() {
        String userName = getUserName();
        int followers = prefs.getInt("followers_" + userName, 0);
        int views = prefs.getInt("views_" + userName, 0);
        int watchtime = prefs.getInt("watchtime_" + userName, 0);
        int foundingNumber = prefs.getInt("foundingNumber_" + userName, 0);
        String payoutStatus = prefs.getString("payoutStatus_" + userName, "not_eligible");
        String claimedAt = prefs.getString("claimedAt_" + userName, "");
        return new CreatorStats(userName, followers, views, watchtime, foundingNumber, payoutStatus, claimedAt);
    }

    public void claimReward(CreatorStats stats) {
        SharedPreferences.Editor editor = prefs.edit();
        if (stats.foundingNumber == 0) {
            int currentFounding = prefs.getInt(KEY_TOTAL_FOUNDING, 0) + 1;
            if (currentFounding <= CreatorStats.FOUNDING_CREATOR_LIMIT) {
                editor.putInt("foundingNumber_" + stats.userName, currentFounding);
                editor.putInt(KEY_TOTAL_FOUNDING, currentFounding);
            }
        }
        String claimedDate = DateFormat.getDateInstance(DateFormat.MEDIUM, new Locale("hi", "IN"))
                .format(new Date());
        editor.putString("payoutStatus_" + stats.userName, "eligible_processing");
        editor.putString("claimedAt_" + stats.userName, claimedDate);
        editor.apply();
    }

    public void clearAllData() {
        prefs.edit()
                .clear()
                .putString(KEY_USER_NAME, "उपयोगकर्ता")
                .apply();
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
