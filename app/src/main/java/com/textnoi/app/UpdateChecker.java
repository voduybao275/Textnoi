package com.textnoi.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Tự động kiểm tra phiên bản mới trên GitHub khi mở app.
 *
 * Cách hoạt động: đọc file version.json ở thư mục gốc của repo
 * (https://raw.githubusercontent.com/voduybao275/Textnoi/main/version.json),
 * so sánh versionCode với bản đang cài. Nếu có bản mới hơn thì hiện hộp
 * thoại yêu cầu cập nhật; bấm "Cập nhật" sẽ tải APK bằng DownloadManager
 * rồi mở trình cài đặt của hệ thống.
 *
 * Để phát hành bản mới: tăng versionCode/versionName trong
 * app/build.gradle, build APK, tải APK mới lên thư mục gốc của repo
 * GitHub, rồi sửa version.json trên GitHub cho khớp (versionCode,
 * versionName, changelog). App cũ sẽ tự báo cập nhật ở lần mở sau.
 */
public final class UpdateChecker {

    private static final String VERSION_URL =
            "https://raw.githubusercontent.com/voduybao275/Textnoi/main/version.json";
    private static final String PREFS_NAME = "textnoi_update";
    private static final String KEY_PENDING_DOWNLOAD_ID = "pending_download_id";
    private static final String KEY_PENDING_APK_URL = "pending_apk_url";
    private static final String KEY_PENDING_VERSION_NAME = "pending_version_name";
    private static final String KEY_SNOOZE_VERSION = "snooze_version";
    private static final String KEY_SNOOZE_UNTIL = "snooze_until";

    // Bấm "Để sau" thì tạm không nhắc lại bản đó trong 1 ngày.
    private static final long SNOOZE_MILLIS = 24L * 60L * 60L * 1000L;

    private UpdateChecker() {
    }

    /** Tự động kiểm tra khi mở app: im lặng nếu không có bản mới hoặc lỗi mạng. */
    public static void checkOnLaunch(Activity activity) {
        resumePendingDownload(activity);
        check(activity, false);
    }

    /** Kiểm tra thủ công từ menu: luôn báo kết quả (mới nhất / có bản mới / lỗi). */
    public static void checkManually(Activity activity) {
        check(activity, true);
    }

    /** Gọi từ MainActivity.onResume: nếu đã cấp quyền cài đặt thì tải tiếp bản đang chờ. */
    public static void resumePending(Activity activity) {
        SharedPreferences prefs = prefs(activity);
        String apkUrl = prefs.getString(KEY_PENDING_APK_URL, null);
        if (apkUrl == null) {
            return;
        }
        if (!canInstallUnknown(activity)) {
            return;
        }
        prefs.edit().remove(KEY_PENDING_APK_URL).apply();
        downloadApk(activity, apkUrl, prefs.getString(KEY_PENDING_VERSION_NAME, ""));
    }

    private static void check(Activity activity, boolean manual) {
        new Thread(() -> {
            try {
                String json = fetchText(VERSION_URL);
                JSONObject obj = new JSONObject(json);
                int remoteCode = obj.optInt("versionCode", 0);
                String remoteName = obj.optString("versionName", "");
                String apkUrl = obj.optString("apkUrl", "");
                String changelog = obj.optString("changelog", "");
                long currentCode = currentVersionCode(activity);
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    if (remoteCode <= 0 || apkUrl.isEmpty()) {
                        if (manual) {
                            Toast.makeText(activity, R.string.update_error_no_info,
                                    Toast.LENGTH_SHORT).show();
                        }
                        return;
                    }
                    if (remoteCode <= currentCode) {
                        if (manual) {
                            Toast.makeText(activity, R.string.update_latest,
                                    Toast.LENGTH_SHORT).show();
                        }
                        return;
                    }
                    if (!manual && isSnoozed(activity, remoteCode)) {
                        return;
                    }
                    showUpdateDialog(activity, remoteCode, remoteName, apkUrl, changelog);
                });
            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    if (manual && !activity.isFinishing() && !activity.isDestroyed()) {
                        Toast.makeText(activity,
                                activity.getString(R.string.update_error, messageOf(e)),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private static void showUpdateDialog(Activity activity, int remoteCode,
                                         String remoteName, String apkUrl, String changelog) {
        String title = activity.getString(R.string.update_title, remoteName);
        String message = changelog.isEmpty()
                ? activity.getString(R.string.update_message_default, remoteName)
                : changelog;
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.update_now, (dialog, which) ->
                        startUpdate(activity, apkUrl, remoteName))
                .setNegativeButton(R.string.update_later, (dialog, which) ->
                        snooze(activity, remoteCode))
                .setCancelable(true)
                .show();
    }

    private static void startUpdate(Activity activity, String apkUrl, String versionName) {
        if (!canInstallUnknown(activity)) {
            // Chưa được phép cài app ngoài CH Play: mở cài đặt để bật quyền,
            // quay lại app sẽ tự tải tiếp.
            prefs(activity).edit()
                    .putString(KEY_PENDING_APK_URL, apkUrl)
                    .putString(KEY_PENDING_VERSION_NAME, versionName)
                    .apply();
            Toast.makeText(activity, R.string.update_need_install_permission,
                    Toast.LENGTH_LONG).show();
            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(intent);
            return;
        }
        downloadApk(activity, apkUrl, versionName);
    }

    private static void downloadApk(Activity activity, String apkUrl, String versionName) {
        String fileName = "TextNoi-" + versionName + ".apk";
        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(apkUrl));
        request.setTitle(activity.getString(R.string.update_download_title, versionName));
        request.setDescription(activity.getString(R.string.update_downloading));
        request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setMimeType("application/vnd.android.package-archive");
        request.setDestinationInExternalFilesDir(activity,
                Environment.DIRECTORY_DOWNLOADS, fileName);
        DownloadManager manager =
                (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        long downloadId = manager.enqueue(request);
        prefs(activity).edit().putLong(KEY_PENDING_DOWNLOAD_ID, downloadId).apply();
        Toast.makeText(activity, R.string.update_downloading, Toast.LENGTH_SHORT).show();

        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id != downloadId) {
                    return;
                }
                try {
                    activity.unregisterReceiver(this);
                } catch (Exception ignored) {
                }
                handleDownloadFinished(activity, manager, downloadId);
            }
        };
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            activity.registerReceiver(receiver, filter);
        }
    }

    private static void resumePendingDownload(Activity activity) {
        SharedPreferences prefs = prefs(activity);
        long downloadId = prefs.getLong(KEY_PENDING_DOWNLOAD_ID, -1);
        if (downloadId < 0) {
            return;
        }
        DownloadManager manager =
                (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        int status = downloadStatus(manager, downloadId);
        if (status == DownloadManager.STATUS_SUCCESSFUL) {
            prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply();
            handleDownloadFinished(activity, manager, downloadId);
        } else if (status == DownloadManager.STATUS_FAILED) {
            prefs.edit().remove(KEY_PENDING_DOWNLOAD_ID).apply();
        }
        // Đang tải dở hoặc đang chờ mạng: để DownloadManager chạy tiếp.
    }

    private static void handleDownloadFinished(Activity activity,
                                               DownloadManager manager, long downloadId) {
        if (downloadStatus(manager, downloadId) != DownloadManager.STATUS_SUCCESSFUL) {
            Toast.makeText(activity, R.string.update_download_failed,
                    Toast.LENGTH_LONG).show();
            return;
        }
        Uri apkUri = manager.getUriForDownloadedFile(downloadId);
        if (apkUri == null) {
            Toast.makeText(activity, R.string.update_download_failed,
                    Toast.LENGTH_LONG).show();
            return;
        }
        // Đề phòng APK trên GitHub chưa phải bản mới (người phát hành quên
        // tải APK mới lên): chỉ cài khi versionCode của file tải về mới hơn
        // bản đang cài, nếu không thì xoá file và báo lại.
        File apkFile = new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                downloadedFileName(manager, downloadId));
        long downloadedCode = downloadedVersionCode(activity, apkFile.getAbsolutePath());
        if (downloadedCode > 0 && downloadedCode <= currentVersionCode(activity)) {
            apkFile.delete();
            Toast.makeText(activity, R.string.update_not_new,
                    Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        activity.startActivity(intent);
    }

    private static int downloadStatus(DownloadManager manager, long downloadId) {
        DownloadManager.Query query = new DownloadManager.Query();
        query.setFilterById(downloadId);
        Cursor cursor = null;
        try {
            cursor = manager.query(query);
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getInt(cursor.getColumnIndex(
                        DownloadManager.COLUMN_STATUS));
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return DownloadManager.STATUS_FAILED;
    }

    private static String downloadedFileName(DownloadManager manager, long downloadId) {
        DownloadManager.Query query = new DownloadManager.Query();
        query.setFilterById(downloadId);
        Cursor cursor = null;
        try {
            cursor = manager.query(query);
            if (cursor != null && cursor.moveToFirst()) {
                String uri = cursor.getString(cursor.getColumnIndex(
                        DownloadManager.COLUMN_LOCAL_URI));
                if (uri != null) {
                    return Uri.parse(uri).getLastPathSegment();
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return "";
    }

    private static long currentVersionCode(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo info;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                info = pm.getPackageInfo(context.getPackageName(),
                        PackageManager.PackageInfoFlags.of(0));
            } else {
                info = pm.getPackageInfo(context.getPackageName(), 0);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return info.getLongVersionCode();
            } else {
                return info.versionCode;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private static long downloadedVersionCode(Context context, String apkPath) {
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo info;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                info = pm.getPackageArchiveInfo(apkPath,
                        PackageManager.PackageInfoFlags.of(0));
            } else {
                info = pm.getPackageArchiveInfo(apkPath, 0);
            }
            if (info == null) {
                return 0;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return info.getLongVersionCode();
            } else {
                return info.versionCode;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private static boolean canInstallUnknown(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return true;
        }
        return context.getPackageManager().canRequestPackageInstalls();
    }

    private static boolean isSnoozed(Context context, int versionCode) {
        SharedPreferences prefs = prefs(context);
        return prefs.getInt(KEY_SNOOZE_VERSION, -1) == versionCode
                && System.currentTimeMillis() < prefs.getLong(KEY_SNOOZE_UNTIL, 0);
    }

    private static void snooze(Context context, int versionCode) {
        prefs(context).edit()
                .putInt(KEY_SNOOZE_VERSION, versionCode)
                .putLong(KEY_SNOOZE_UNTIL, System.currentTimeMillis() + SNOOZE_MILLIS)
                .apply();
    }

    private static String fetchText(String urlString) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(urlString);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", "TextNoi-Updater");
            InputStream input = connection.getInputStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"));
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
            return builder.toString();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String messageOf(Exception e) {
        String message = e.getMessage();
        return message == null || message.isEmpty() ? "lỗi mạng" : message;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
