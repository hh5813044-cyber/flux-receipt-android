package com.flux.receipt;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.FormBody;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Client for the FLUX TMS endpoints used by the 订单回单 screen.
 *
 * The web UI uses a Flash upload control. The Android client posts the same
 * multipart request directly and then re-queries the order to verify that the
 * server changed 图片上传 to 已上传.
 */
public final class TmsClient {
    public static final String BASE_URL = "http://106.15.124.67:8080/fluxTms/";
    private static final MediaType FORM = MediaType.parse("application/x-www-form-urlencoded");
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String DEFAULT_ORG_CODE = "002";
    private static final TmsClient INSTANCE = new TmsClient();

    private final MemoryCookieJar cookieJar = new MemoryCookieJar();
    private String sessionUserId = "";
    private UserProfile currentUserProfile;
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build();

    private TmsClient() {
    }

    public static TmsClient getInstance() {
        return INSTANCE;
    }

    public boolean isLoggedIn() {
        return !cookieJar.cookies.isEmpty();
    }

    /** Used after the optional embedded-web login succeeds. */
    public void importCookieHeader(String cookieHeader) {
        cookieJar.cookies.clear();
        sessionUserId = "";
        currentUserProfile = null;
        if (cookieHeader == null || cookieHeader.trim().isEmpty()) {
            return;
        }
        HttpUrl url = HttpUrl.parse(BASE_URL);
        for (String part : cookieHeader.split(";")) {
            String pair = part.trim();
            if (!pair.isEmpty() && pair.contains("=")) {
                Cookie cookie = Cookie.parse(url, pair);
                if (cookie != null) {
                    cookieJar.cookies.add(cookie);
                }
            }
        }
    }

    public void clearSession() {
        cookieJar.cookies.clear();
        sessionUserId = "";
        currentUserProfile = null;
    }

    public synchronized String getSessionUserId() {
        return sessionUserId;
    }

    public synchronized UserProfile getCachedUserProfile() {
        return currentUserProfile;
    }

    public void login(String username, String password) throws IOException {
        String user = OrderParser.normalizeInput(username);
        if (user.isEmpty() || password == null || password.isEmpty()) {
            throw new IOException("请输入用户名和密码");
        }

        cookieJar.cookies.clear();
        sessionUserId = "";
        currentUserProfile = null;
        RequestBody form = new FormBody.Builder()
                .add("opr", "1001")
                .add("theme", "Workplace1H")
                .add("language_", "cn")
                .add("htmlColor", "HtmlColor1")
                .add("htmlDbType", "SEC")
                .add("loginTmsCheck", "on")
                .add("ekeyNo", "")
                .add("userId", user)
                .add("pw", password)
                .add("language", "cn")
                .build();
        Request request = new Request.Builder()
                .url(BASE_URL + "Login")
                .post(form)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException("登录请求失败（HTTP " + response.code() + "）");
            }
            boolean loginPageStillPresent =
                    body.contains("id=\"userId\"") && body.contains("id=\"pw\"");
            if (loginPageStillPresent || cookieJar.cookies.isEmpty()) {
                throw new IOException("登录失败，请检查账号或密码");
            }
        }

        refreshSessionUserId();
    }

    /**
     * Returns the user ID that TMS associates with the current authenticated
     * session. The user management screen uses this same value as 用户ID.
     */
    public synchronized String refreshSessionUserId() throws IOException {
        Request request = new Request.Builder()
                .url(BASE_URL + "basCommonAction.getSessionUserId.action")
                .post(RequestBody.create(new byte[0], null))
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body() == null ? "" : response.body().string().trim();
            if (!response.isSuccessful() || body.contains("<html") || body.contains("<script")
                    || body.contains("id=\"userId\"")) {
                throw new OrderParser.SessionExpiredException();
            }
            String normalized = body;
            if (normalized.length() >= 2
                    && normalized.startsWith("\"")
                    && normalized.endsWith("\"")) {
                normalized = normalized.substring(1, normalized.length() - 1);
            }
            normalized = normalized.trim();
            if (normalized.isEmpty() || normalized.length() >= 200
                    || "null".equalsIgnoreCase(normalized)) {
                throw new OrderParser.SessionExpiredException();
            }
            sessionUserId = normalized;
            return sessionUserId;
        }
    }

    /**
     * Reads 系统管理 → 用户管理 by matching the logged-in session's 用户ID
     * (query field commonObject.UDF01).
     */
    public synchronized UserProfile queryCurrentUserProfile() throws IOException {
        if (sessionUserId.isEmpty()) {
            refreshSessionUserId();
        }

        FormBody fields = new FormBody.Builder()
                .add("commonObject.UDF01", sessionUserId)
                .add("commonObject.UDF02", "")
                .add("commonObject.UDF03", "")
                .add("commonObject.UDF04", "")
                .add("commonObject.UDF08", "")
                .add("commonObject.UDF06", "")
                .add("commonObject.UDF06NAME", "")
                .add("queryFunctionId", "NT_SYS102_Q")
                .add("gridFunctionId", "NT_SYS102_L")
                .add("pageFlag", "")
                .add("orderByStr", " order by USERID")
                .add("where_flag", "Y")
                .add("button_keyId", "")
                .add("groupByStr", "")
                .add("_", "")
                .build();
        Request request = new Request.Builder()
                .url(BASE_URL + "basCommonAction.jspTagQueryGridResultSet.action")
                .post(fields)
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException("用户资料查询失败（HTTP " + response.code() + "）");
            }
            List<UserProfile> profiles = UserProfileParser.parse(body);
            for (UserProfile profile : profiles) {
                if (sessionUserId.equals(profile.userId)) {
                    currentUserProfile = profile;
                    return profile;
                }
            }
            throw new IOException("用户管理中未找到当前登录用户：" + sessionUserId);
        }
    }

    public List<Order> queryOrders(String rawOriginalOrderNo) throws IOException {
        String originalOrderNo = OrderParser.normalizeInput(rawOriginalOrderNo);
        if (originalOrderNo.isEmpty()) {
            throw new IOException("请扫描或输入货主原单号");
        }

        refreshSessionUserId();
        if (currentUserProfile == null) {
            try {
                queryCurrentUserProfile();
            } catch (OrderParser.SessionExpiredException exception) {
                throw exception;
            } catch (IOException ignored) {
                // A user without user-management access can still use receipt queries.
            }
        }

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        // A wider period than the web default prevents valid older receipts from being hidden.
        String startDate = today.minusDays(366).toString();
        String endDate = today.toString();

        FormBody.Builder fields = new FormBody.Builder()
                .add("commonObject.UDF66", "")
                .add("commonObject.UDF01", "")
                .add("commonObject.UDF42", originalOrderNo)
                .add("commonObject.UDF43", "")
                .add("commonObject.UDF09", "")
                .add("commonObject.UDF04", "")
                .add("commonObject.UDF05", "ORDER_TIME")
                .add("commonObject.UDF06", startDate)
                .add("commonObject.UDF08", endDate)
                .add("commonObject.UDF48", "")
                .add("commonObject.UDF45", "")
                .add("commonObject.UDF100", "")
                .add("commonObject.UDF102", "")
                .add("commonObject.UDF110", "")
                .add("commonObject.UDF201", organizationCode())
                .add("commonObject.UDF202", "")
                .add("commonObject.UDF53", "")
                .add("commonObject.UDF02", "")
                .add("commonObject.UDF02NAME", "")
                .add("commonObject.UDF52", "")
                .add("commonObject.UDF31", "")
                .add("commonObject.UDF32NAME", "")
                .add("commonObject.UDF41", "")
                .add("commonObject.UDF42NAME", "")
                .add("commonObject.UDF15", "")
                .add("commonObject.UDF18", "")
                .add("queryFunctionId", "NT_CONFIRM_RE_01_Q1")
                .add("gridFunctionId", "NT_CONFIRM_RE_02_LH")
                .add("pageFlag", "Y")
                .add("orderByStr", "")
                .add("where_flag", "Y")
                .add("button_keyId", "")
                .add("groupByStr", "")
                .add("_", "");

        Request request = new Request.Builder()
                .url(BASE_URL + "basCommonAction.jspTagQueryGridResultSet.action")
                .post(fields.build())
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException("订单查询失败（HTTP " + response.code() + "）");
            }
            return OrderParser.parse(body);
        }
    }

    private String organizationCode() {
        UserProfile profile = currentUserProfile;
        if (profile != null && !profile.permissionOrganizationCode.isEmpty()) {
            return profile.permissionOrganizationCode;
        }
        return DEFAULT_ORG_CODE;
    }

    public boolean uploadReceipt(
            Context context,
            Order order,
            Uri imageUri,
            String documentTypeCode
    ) throws IOException {
        if (order == null || order.keyId.isEmpty()) {
            throw new IOException("请先选择订单");
        }
        if (imageUri == null) {
            throw new IOException("请先拍照或选择回单图片");
        }
        String typeCode = OrderParser.normalizeInput(documentTypeCode);
        if (typeCode.isEmpty()) {
            throw new IOException("请选择单据类型");
        }

        ContentResolver resolver = context.getContentResolver();
        String fileName = resolveFileName(resolver, imageUri);
        String mime = resolver.getType(imageUri);
        if (mime == null || !mime.startsWith("image/")) {
            mime = "image/jpeg";
        }
        byte[] bytes = readAllBytes(resolver, imageUri);
        if (bytes.length == 0) {
            throw new IOException("所选图片为空");
        }

        RequestBody fileBody = RequestBody.create(bytes, MediaType.parse(mime));
        MultipartBody multipart = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("attachment", fileName, fileBody)
                .build();

        HttpUrl url = HttpUrl.parse(BASE_URL + "imageAction.uploadImageForId.action")
                .newBuilder()
                .addQueryParameter("spName", "SPDOC_BL_ORDER_NO_UPLOAD")
                .addQueryParameter("actionType", "")
                .addQueryParameter("ruleStr", "_")
                .addQueryParameter("rowId", order.keyId)
                .addQueryParameter("flag", "")
                .addQueryParameter("localFilepath", "")
                .addQueryParameter("gridFunctionId", typeCode)
                .build();
        Request request = new Request.Builder().url(url).post(multipart).build();

        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException("图片上传失败（HTTP " + response.code() + "）");
            }
            if (body.contains("id=\"userId\"") && body.contains("id=\"pw\"")) {
                throw new OrderParser.SessionExpiredException();
            }
            return true;
        }
    }

    private static byte[] readAllBytes(ContentResolver resolver, Uri uri) throws IOException {
        try (InputStream input = resolver.openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) {
                throw new IOException("无法读取所选图片");
            }
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static String resolveFileName(ContentResolver resolver, Uri uri) {
        String name = null;
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME},
                null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    name = cursor.getString(index);
                }
            }
        } catch (RuntimeException ignored) {
            // Some providers do not implement DISPLAY_NAME; use a stable fallback.
        }
        if (name == null || name.trim().isEmpty()) {
            name = "receipt_" + System.currentTimeMillis() + ".jpg";
        }
        return name;
    }

    private static final class MemoryCookieJar implements CookieJar {
        private final List<Cookie> cookies = new ArrayList<>();

        @Override
        public synchronized void saveFromResponse(HttpUrl url, List<Cookie> received) {
            for (Cookie incoming : received) {
                cookies.removeIf(existing ->
                        existing.name().equals(incoming.name())
                                && existing.domain().equals(incoming.domain())
                                && existing.path().equals(incoming.path()));
                cookies.add(incoming);
            }
        }

        @Override
        public synchronized List<Cookie> loadForRequest(HttpUrl url) {
            long now = System.currentTimeMillis();
            cookies.removeIf(cookie -> cookie.expiresAt() < now);
            List<Cookie> matching = new ArrayList<>();
            for (Cookie cookie : cookies) {
                if (cookie.matches(url)) {
                    matching.add(cookie);
                }
            }
            return matching.isEmpty() ? Collections.emptyList() : matching;
        }
    }
}
