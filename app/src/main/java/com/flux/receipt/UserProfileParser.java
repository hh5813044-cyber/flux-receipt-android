package com.flux.receipt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses the TMS 系统管理 → 用户管理 grid (function IDs NT_SYS102_Q / NT_SYS102_L).
 *
 * Data-column positions in the server response:
 * 0 序号, 1 用户ID, 2 用户名, 3 角色, 4 用户类型, 5 手机,
 * 6 物流机构, 7 权限类型, 8-12 ...权限机构, 13-14 配送站, 15 KEYID.
 */
public final class UserProfileParser {
    private static final String GRID_MARKER = ";[##########]";

    private UserProfileParser() {
    }

    public static List<UserProfile> parse(String responseBody) throws IOException {
        if (responseBody == null) {
            throw new IOException("服务器返回为空");
        }
        if (responseBody.contains("id=\"userId\"") || responseBody.contains("name=\"login\"")) {
            throw new OrderParser.SessionExpiredException();
        }

        String jsonText = responseBody.replace("\uFEFF", "").trim();
        int marker = jsonText.indexOf(GRID_MARKER);
        if (marker >= 0) {
            jsonText = jsonText.substring(0, marker).trim();
        }
        if (!jsonText.startsWith("[")) {
            throw new IOException("无法识别用户资料查询结果");
        }

        try {
            JSONArray rows = new JSONArray(jsonText);
            List<UserProfile> result = new ArrayList<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONArray row = rows.optJSONArray(i);
                if (row == null || row.length() < 13) {
                    continue;
                }
                result.add(new UserProfile(
                        value(row, 1),
                        value(row, 2),
                        value(row, 3),
                        value(row, 4),
                        value(row, 5),
                        value(row, 6),
                        value(row, 7),
                        value(row, 12)
                ));
            }
            return result;
        } catch (JSONException exception) {
            throw new IOException("用户资料数据格式异常", exception);
        }
    }

    private static String value(JSONArray row, int index) {
        Object value = row.opt(index);
        if (value == null || value == JSONObject.NULL) {
            return "";
        }
        return String.valueOf(value);
    }
}
