package com.flux.receipt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class OrderParser {
    private static final String GRID_MARKER = ";[##########]";

    private OrderParser() {
    }

    /**
     * Only surrounding whitespace is removed. Leading zeroes and the original
     * spelling of a scanned or typed order number are preserved.
     */
    public static String normalizeInput(String raw) {
        return raw == null ? "" : raw.trim();
    }

    public static List<Order> parse(String responseBody) throws IOException {
        if (responseBody == null) {
            throw new IOException("服务器返回为空");
        }
        if (responseBody.contains("id=\"userId\"") || responseBody.contains("name=\"login\"")) {
            throw new SessionExpiredException();
        }

        String jsonText = responseBody;
        int marker = jsonText.indexOf(GRID_MARKER);
        if (marker >= 0) {
            jsonText = jsonText.substring(0, marker);
        }
        jsonText = jsonText.replace("\uFEFF", "").trim();
        if (!jsonText.startsWith("[")) {
            throw new IOException("无法识别订单查询结果");
        }

        try {
            JSONArray rows = new JSONArray(jsonText);
            List<Order> orders = new ArrayList<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONArray row = rows.optJSONArray(i);
                if (row == null || row.length() < 23) {
                    continue;
                }
                String orderNo = value(row, 22);
                String keyId = row.length() > 24 ? value(row, 24) : orderNo;
                orders.add(new Order(
                        value(row, 2),
                        value(row, 3),
                        value(row, 4),
                        value(row, 5),
                        value(row, 6),
                        value(row, 11),
                        value(row, 13),
                        value(row, 14),
                        value(row, 15),
                        value(row, 16),
                        value(row, 17),
                        value(row, 18),
                        value(row, 19),
                        value(row, 20),
                        orderNo,
                        value(row, 23),
                        keyId
                ));
            }
            return orders;
        } catch (JSONException exception) {
            throw new IOException("订单数据格式异常", exception);
        }
    }

    private static String value(JSONArray row, int index) {
        Object value = row.opt(index);
        if (value == null || value == JSONObject.NULL) {
            return "";
        }
        return String.valueOf(value);
    }

    public static final class SessionExpiredException extends IOException {
        public SessionExpiredException() {
            super("登录已失效，请重新登录");
        }
    }
}
