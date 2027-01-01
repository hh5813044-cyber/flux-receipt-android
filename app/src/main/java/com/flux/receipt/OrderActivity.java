package com.flux.receipt;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class OrderActivity extends AppCompatActivity {
    private static final String[] TYPE_NAMES = {"签收正常", "已发运", "已回单"};
    private static final String[] TYPE_CODES = {"95", "70", "97"};

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final TmsClient client = TmsClient.getInstance();
    private final List<Order> orders = new ArrayList<>();

    private EditText orderInput;
    private MaterialButton scanButton;
    private MaterialButton queryButton;
    private TextView statusText;
    private LinearLayout resultsContainer;
    private LinearLayout uploadPanel;
    private ImageView previewImage;
    private TextView chosenFileText;
    private MaterialButton uploadButton;
    private Spinner typeSpinner;
    private ScrollView uploadScrollView;
    private ScrollView settingsScrollView;
    private TextView uploadTabView;
    private TextView settingsTabView;
    private TextView settingsUserIdValue;
    private TextView settingsUserNameValue;
    private TextView settingsLogisticsValue;
    private TextView settingsStatusText;
    private MaterialButton refreshProfileButton;
    private boolean profileLoading;

    private Order selectedOrder;
    private Uri selectedImageUri;
    private String selectedFileName;
    private Uri pendingCameraUri;
    private File pendingCameraFile;
    private String lastQueryNo = "";
    private boolean busy;

    private final ActivityResultLauncher<Intent> scannerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String value = result.getData().getStringExtra(ScanActivity.EXTRA_SCANNED_VALUE);
                    value = OrderParser.normalizeInput(value);
                    if (!value.isEmpty()) {
                        orderInput.setText(value);
                        orderInput.setSelection(value.length());
                        queryOrders(value);
                    }
                }
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && pendingCameraUri != null) {
                    setSelectedImage(pendingCameraUri, pendingCameraFile == null
                            ? null : pendingCameraFile.getName());
                }
            });

    private final ActivityResultLauncher<String[]> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    setSelectedImage(uri, null);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!client.isLoggedIn()) {
            returnToLogin();
            return;
        }
        setContentView(buildContent());
        loadCurrentUserProfile(false);
    }

    private View buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(243, 246, 250));
        root.setFitsSystemWindows(true);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(Color.rgb(7, 63, 109));
        header.setPadding(dp(18), dp(14), dp(12), dp(14));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = text("订单回单", Color.WHITE, 24, true);
        titles.addView(title);
        TextView subtitle = text("扫码 · 匹配货主 · 拍照上传", Color.rgb(202, 226, 245), 13, false);
        titles.addView(subtitle);
        header.addView(titles, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView logout = text("退出", Color.WHITE, 15, false);
        logout.setGravity(Gravity.CENTER);
        logout.setPadding(dp(14), dp(10), dp(14), dp(10));
        logout.setOnClickListener(view -> logout());
        header.addView(logout);

        root.addView(buildTabBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout tabContainer = new FrameLayout(this);
        root.addView(tabContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        uploadScrollView = new ScrollView(this);
        uploadScrollView.setFillViewport(true);
        tabContainer.addView(uploadScrollView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(15), dp(15), dp(15), dp(30));
        uploadScrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialCardView queryCard = card();
        LinearLayout queryBody = new LinearLayout(this);
        queryBody.setOrientation(LinearLayout.VERTICAL);
        queryBody.setPadding(dp(17), dp(17), dp(17), dp(17));
        queryCard.addView(queryBody);

        queryBody.addView(text("扫描或输入货主原单号", Color.rgb(23, 33, 43), 19, true));
        TextView queryTip = text("二维码、条形码及手动输入使用同一查询流程", Color.rgb(96, 112, 128), 13, false);
        queryBody.addView(queryTip, topParams(5));

        orderInput = new EditText(this);
        orderInput.setHint("货主原单号");
        orderInput.setSingleLine(true);
        orderInput.setTextSize(18);
        orderInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        orderInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        orderInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                queryOrders(orderInput.getText().toString());
                return true;
            }
            return false;
        });
        TextInputLayout inputLayout = outlined(orderInput);
        queryBody.addView(inputLayout, topParams(16, ViewGroup.LayoutParams.MATCH_PARENT, dp(58)));

        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.CENTER_VERTICAL);
        scanButton = button("扫码识别", Color.rgb(7, 63, 109), Color.WHITE);
        scanButton.setOnClickListener(view -> scannerLauncher.launch(
                new Intent(this, ScanActivity.class)));
        LinearLayout.LayoutParams scanParams = new LinearLayout.LayoutParams(0, dp(52), 1f);
        scanParams.topMargin = dp(13);
        scanParams.rightMargin = dp(6);
        buttonRow.addView(scanButton, scanParams);

        queryButton = button("查询订单", Color.rgb(15, 157, 115), Color.WHITE);
        queryButton.setOnClickListener(view -> queryOrders(orderInput.getText().toString()));
        LinearLayout.LayoutParams queryParams = new LinearLayout.LayoutParams(0, dp(52), 1f);
        queryParams.topMargin = dp(13);
        queryParams.leftMargin = dp(6);
        buttonRow.addView(queryButton, queryParams);
        queryBody.addView(buttonRow);

        statusText = text("", Color.rgb(11, 103, 178), 14, false);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, dp(10), 0, dp(1));
        queryBody.addView(statusText);

        content.addView(queryCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        resultsContainer = new LinearLayout(this);
        resultsContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(resultsContainer);

        uploadPanel = new LinearLayout(this);
        uploadPanel.setOrientation(LinearLayout.VERTICAL);
        uploadPanel.setVisibility(View.GONE);
        content.addView(uploadPanel, topParams(14));

        settingsScrollView = buildSettingsView();
        settingsScrollView.setVisibility(View.GONE);
        tabContainer.addView(settingsScrollView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        return root;
    }

    private LinearLayout buildTabBar() {
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setBackgroundColor(Color.WHITE);
        tabBar.setPadding(dp(8), dp(8), dp(8), dp(8));
        tabBar.setElevation(dp(2));

        uploadTabView = tabLabel("回单上传");
        uploadTabView.setOnClickListener(view -> selectTab(0));
        tabBar.addView(uploadTabView, tabParams(4, 4));

        settingsTabView = tabLabel("设置");
        settingsTabView.setOnClickListener(view -> selectTab(1));
        tabBar.addView(settingsTabView, tabParams(4, 0));
        styleTab(uploadTabView, true);
        styleTab(settingsTabView, false);
        return tabBar;
    }

    private TextView tabLabel(String label) {
        TextView tab = text(label, Color.rgb(96, 112, 128), 16, false);
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(dp(10), dp(13), dp(10), dp(13));
        return tab;
    }

    private LinearLayout.LayoutParams tabParams(int leftDp, int rightDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1f);
        params.leftMargin = dp(leftDp);
        params.rightMargin = dp(rightDp);
        return params;
    }

    private void selectTab(int index) {
        boolean settingsSelected = index == 1;
        uploadScrollView.setVisibility(settingsSelected ? View.GONE : View.VISIBLE);
        settingsScrollView.setVisibility(settingsSelected ? View.VISIBLE : View.GONE);
        styleTab(uploadTabView, !settingsSelected);
        styleTab(settingsTabView, settingsSelected);
        if (settingsSelected) {
            UserProfile cached = client.getCachedUserProfile();
            if (cached != null && !profileLoading) {
                renderUserProfile(cached);
            } else {
                loadCurrentUserProfile(false);
            }
        }
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setTextColor(selected ? Color.rgb(7, 84, 139) : Color.rgb(96, 112, 128));
        tab.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        tab.setBackground(selected ? rounded(Color.rgb(232, 243, 251), 13) : null);
    }

    private ScrollView buildSettingsView() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(243, 246, 250));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(15), dp(15), dp(15), dp(30));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialCardView accountCard = card();
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(18), dp(18), dp(20));
        accountCard.addView(body);

        TextView title = text("我的账号", Color.rgb(23, 33, 43), 20, true);
        body.addView(title);
        TextView explanation = text(
                "通过当前登录用户ID，从 TMS“系统管理 → 用户管理”读取资料",
                Color.rgb(96, 112, 128),
                13,
                false
        );
        explanation.setLineSpacing(dp(2), 1f);
        body.addView(explanation, topParams(6));

        body.addView(profileLabel("用户名"), topParams(20));
        settingsUserNameValue = text("读取中…", Color.rgb(23, 33, 43), 25, true);
        body.addView(settingsUserNameValue, topParams(3));

        body.addView(profileLabel("物流机构"), topParams(18));
        settingsLogisticsValue = text("读取中…", Color.rgb(7, 84, 139), 21, true);
        body.addView(settingsLogisticsValue, topParams(3));

        body.addView(profileLabel("用户ID"), topParams(18));
        settingsUserIdValue = text("读取中…", Color.rgb(23, 33, 43), 17, true);
        body.addView(settingsUserIdValue, topParams(3));

        settingsStatusText = text("正在读取账号资料…", Color.rgb(11, 103, 178), 13, false);
        settingsStatusText.setPadding(dp(12), dp(10), dp(12), dp(10));
        settingsStatusText.setBackground(rounded(Color.rgb(232, 243, 251), 11));
        body.addView(settingsStatusText, topParams(18));

        refreshProfileButton = button(
                "刷新账号资料",
                Color.rgb(232, 243, 251),
                Color.rgb(11, 103, 178)
        );
        refreshProfileButton.setOnClickListener(view -> loadCurrentUserProfile(true));
        body.addView(refreshProfileButton,
                topParams(14, ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));

        content.addView(accountCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialCardView connectionCard = card();
        LinearLayout connectionBody = new LinearLayout(this);
        connectionBody.setOrientation(LinearLayout.VERTICAL);
        connectionBody.setPadding(dp(18), dp(17), dp(18), dp(17));
        connectionCard.addView(connectionBody);
        connectionBody.addView(text("当前连接", Color.rgb(23, 33, 43), 18, true));
        connectionBody.addView(profileLabel("TMS 服务地址"), topParams(14));
        connectionBody.addView(text(
                TmsClient.BASE_URL,
                Color.rgb(72, 89, 105),
                14,
                false
        ), topParams(4));
        TextView logoutHint = text(
                "需要切换账号时，请点击右上角“退出”，再使用其他账号登录。",
                Color.rgb(96, 112, 128),
                13,
                false
        );
        logoutHint.setLineSpacing(dp(2), 1f);
        connectionBody.addView(logoutHint, topParams(16));
        content.addView(connectionCard, topParams(14));

        return scroll;
    }

    private TextView profileLabel(String label) {
        return text(label, Color.rgb(96, 112, 128), 13, false);
    }

    private void loadCurrentUserProfile(boolean force) {
        if (profileLoading) {
            return;
        }
        UserProfile cached = client.getCachedUserProfile();
        if (!force && cached != null) {
            renderUserProfile(cached);
            return;
        }

        profileLoading = true;
        if (settingsStatusText != null) {
            settingsStatusText.setText("正在从用户管理读取账号资料…");
            settingsStatusText.setTextColor(Color.rgb(11, 103, 178));
            settingsStatusText.setBackground(rounded(Color.rgb(232, 243, 251), 11));
        }
        if (refreshProfileButton != null) {
            refreshProfileButton.setEnabled(false);
            refreshProfileButton.setText("正在读取…");
        }

        executor.execute(() -> {
            try {
                UserProfile profile = client.queryCurrentUserProfile();
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    profileLoading = false;
                    if (refreshProfileButton != null) {
                        refreshProfileButton.setEnabled(true);
                        refreshProfileButton.setText("刷新账号资料");
                    }
                    renderUserProfile(profile);
                });
            } catch (Exception exception) {
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    profileLoading = false;
                    if (refreshProfileButton != null) {
                        refreshProfileButton.setEnabled(true);
                        refreshProfileButton.setText("重新读取");
                    }
                    if (exception instanceof OrderParser.SessionExpiredException) {
                        sessionExpired();
                        return;
                    }
                    String message = exception.getMessage() == null
                            ? "账号资料读取失败" : exception.getMessage();
                    if (settingsStatusText != null) {
                        settingsStatusText.setText(message);
                        settingsStatusText.setTextColor(Color.rgb(199, 53, 53));
                        settingsStatusText.setBackground(rounded(Color.rgb(253, 235, 235), 11));
                    }
                    if (settingsUserIdValue != null) {
                        settingsUserIdValue.setText("读取失败");
                        settingsUserNameValue.setText("读取失败");
                        settingsLogisticsValue.setText("读取失败");
                    }
                });
            }
        });
    }

    private void renderUserProfile(UserProfile profile) {
        if (settingsUserIdValue == null) {
            return;
        }
        settingsUserIdValue.setText(profile.userId);
        settingsUserNameValue.setText(profile.displayUserName());
        settingsLogisticsValue.setText(profile.displayLogisticsOrganization());
        settingsStatusText.setText("已与 TMS 用户管理同步");
        settingsStatusText.setTextColor(Color.rgb(15, 125, 92));
        settingsStatusText.setBackground(rounded(Color.rgb(232, 248, 240), 11));
    }

    private void queryOrders(String rawValue) {
        if (busy) {
            return;
        }
        final String value = OrderParser.normalizeInput(rawValue);
        if (value.isEmpty()) {
            Toast.makeText(this, "请扫描或输入货主原单号", Toast.LENGTH_SHORT).show();
            orderInput.requestFocus();
            return;
        }
        orderInput.setText(value);
        orderInput.setSelection(value.length());
        hideKeyboard();
        setBusy(true, "正在查询订单…", Color.rgb(11, 103, 178));

        executor.execute(() -> {
            try {
                List<Order> result = client.queryOrders(value);
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setBusy(false, "", Color.rgb(11, 103, 178));
                    lastQueryNo = value;
                    orders.clear();
                    orders.addAll(result);
                    selectedImageUri = null;
                    selectedFileName = null;
                    // A single match is ready for review; multiple matches require an explicit choice.
                    selectedOrder = orders.size() == 1 ? orders.get(0) : null;
                    if (orders.isEmpty()) {
                        statusText.setText("未找到匹配订单，请检查货主原单号");
                        statusText.setTextColor(Color.rgb(199, 53, 53));
                    } else {
                        statusText.setText("查询完成，共 " + orders.size() + " 个匹配订单");
                        statusText.setTextColor(Color.rgb(15, 125, 92));
                    }
                    renderResults();
                    renderUploadPanel();
                });
            } catch (Exception exception) {
                mainHandler.post(() -> handleQueryError(exception));
            }
        });
    }

    private void handleQueryError(Exception exception) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        setBusy(false, "", Color.rgb(199, 53, 53));
        if (exception instanceof OrderParser.SessionExpiredException) {
            sessionExpired();
            return;
        }
        orders.clear();
        selectedOrder = null;
        renderResults();
        renderUploadPanel();
        String message = exception.getMessage() == null ? "查询失败，请稍后重试" : exception.getMessage();
        statusText.setText(message);
        statusText.setTextColor(Color.rgb(199, 53, 53));
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void renderResults() {
        resultsContainer.removeAllViews();
        if (orders.isEmpty()) {
            return;
        }

        TextView hint = text(
                orders.size() > 1
                        ? "找到 " + orders.size() + " 个订单，请按货主名称选择"
                        : "找到 1 个订单，请核对订单信息",
                Color.rgb(7, 84, 139),
                15,
                true
        );
        hint.setPadding(dp(3), dp(17), dp(3), dp(5));
        resultsContainer.addView(hint);

        for (Order order : orders) {
            boolean chosen = order.sameOrder(selectedOrder);
            MaterialCardView card = card();
            card.setRadius(dp(17));
            card.setStrokeWidth(dp(chosen ? 3 : 1));
            card.setStrokeColor(Color.rgb(chosen ? 15 : 220, chosen ? 157 : 228, chosen ? 115 : 236));
            card.setCardBackgroundColor(chosen ? Color.rgb(244, 252, 248) : Color.WHITE);

            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(17), dp(15), dp(17), dp(15));
            card.addView(body);

            LinearLayout ownerLine = new LinearLayout(this);
            ownerLine.setOrientation(LinearLayout.HORIZONTAL);
            ownerLine.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = text("货主名称", Color.rgb(96, 112, 128), 13, false);
            ownerLine.addView(label);
            if (chosen) {
                TextView tag = text("  ✓ 已选择", Color.rgb(15, 125, 92), 13, true);
                ownerLine.addView(tag);
            }
            body.addView(ownerLine);

            TextView owner = text(order.displayOwnerName(), Color.rgb(23, 33, 43), 22, true);
            body.addView(owner, topParams(2));

            TextView detail = text(
                    "订单号：" + show(order.orderNo)
                            + "\n订单状态：" + show(order.orderStatus)
                            + "　图片：" + show(order.imageStatus),
                    Color.rgb(72, 89, 105),
                    14,
                    false
            );
            detail.setLineSpacing(dp(3), 1f);
            body.addView(detail, topParams(9));

            String extra = "运单号：" + show(order.waybillNo);
            if (!order.receivingCompany.isEmpty()) {
                extra += "　收货单位：" + order.receivingCompany;
            }
            TextView extraView = text(extra, Color.rgb(112, 126, 140), 13, false);
            body.addView(extraView, topParams(6));

            card.setOnClickListener(view -> {
                if (busy) {
                    return;
                }
                if (selectedOrder == null || !selectedOrder.sameOrder(order)) {
                    selectedImageUri = null;
                    selectedFileName = null;
                }
                selectedOrder = order;
                renderResults();
                renderUploadPanel();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(9);
            resultsContainer.addView(card, params);
        }
    }

    private void renderUploadPanel() {
        uploadPanel.removeAllViews();
        typeSpinner = null;
        previewImage = null;
        chosenFileText = null;
        uploadButton = null;

        if (selectedOrder == null) {
            uploadPanel.setVisibility(View.GONE);
            return;
        }
        uploadPanel.setVisibility(View.VISIBLE);

        MaterialCardView card = card();
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(17), dp(17), dp(17), dp(18));
        card.addView(body);
        uploadPanel.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        body.addView(text("确认订单并上传回单", Color.rgb(23, 33, 43), 19, true));

        TextView chosen = text(
                "货主名称：" + selectedOrder.displayOwnerName()
                        + "\n订单号：" + show(selectedOrder.orderNo)
                        + "　当前图片：" + show(selectedOrder.imageStatus),
                Color.rgb(7, 84, 139),
                15,
                false
        );
        chosen.setLineSpacing(dp(4), 1f);
        chosen.setPadding(dp(13), dp(11), dp(13), dp(11));
        chosen.setBackground(rounded(Color.rgb(232, 243, 251), 12));
        body.addView(chosen, topParams(12));

        TextView typeLabel = text("单据类型", Color.rgb(72, 89, 105), 14, true);
        body.addView(typeLabel, topParams(16));
        typeSpinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, TYPE_NAMES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        typeSpinner.setAdapter(adapter);
        typeSpinner.setSelection(0);
        body.addView(typeSpinner, topParams(4, ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        TextView imageLabel = text("回单图片", Color.rgb(72, 89, 105), 14, true);
        body.addView(imageLabel, topParams(12));

        LinearLayout imageButtons = new LinearLayout(this);
        imageButtons.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton capture = button("拍照", Color.rgb(11, 103, 178), Color.WHITE);
        capture.setOnClickListener(view -> capturePhoto());
        LinearLayout.LayoutParams captureParams = new LinearLayout.LayoutParams(0, dp(50), 1f);
        captureParams.rightMargin = dp(6);
        imageButtons.addView(capture, captureParams);

        MaterialButton gallery = button("从相册选择", Color.rgb(232, 243, 251), Color.rgb(11, 103, 178));
        gallery.setOnClickListener(view -> galleryLauncher.launch(new String[]{"image/*"}));
        LinearLayout.LayoutParams galleryParams = new LinearLayout.LayoutParams(0, dp(50), 1f);
        galleryParams.leftMargin = dp(6);
        imageButtons.addView(gallery, galleryParams);
        body.addView(imageButtons, topParams(7));

        chosenFileText = text("尚未选择图片", Color.rgb(112, 126, 140), 13, false);
        body.addView(chosenFileText, topParams(10));

        previewImage = new ImageView(this);
        previewImage.setAdjustViewBounds(true);
        previewImage.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        previewImage.setBackground(rounded(Color.rgb(238, 242, 246), 12));
        previewImage.setPadding(dp(5), dp(5), dp(5), dp(5));
        previewImage.setVisibility(View.GONE);
        body.addView(previewImage, topParams(9, ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        uploadButton = button("上传回单", Color.rgb(15, 157, 115), Color.WHITE);
        uploadButton.setTextSize(17);
        uploadButton.setOnClickListener(view -> uploadSelectedReceipt());
        body.addView(uploadButton, topParams(16, ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));

        if (selectedImageUri != null) {
            showSelectedImagePreview();
        } else {
            uploadButton.setEnabled(false);
            uploadButton.setAlpha(0.55f);
        }
    }

    private void capturePhoto() {
        if (busy) {
            return;
        }
        try {
            File external = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            File directory = new File(external, "receipts");
            if (!directory.exists() && !directory.mkdirs()) {
                throw new IllegalStateException("无法创建照片目录");
            }
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            pendingCameraFile = new File(directory, "RECEIPT_" + stamp + ".jpg");
            pendingCameraUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", pendingCameraFile);
            takePictureLauncher.launch(pendingCameraUri);
        } catch (Exception exception) {
            Toast.makeText(this, "无法打开相机：" + exception.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void setSelectedImage(Uri uri, String fallbackName) {
        selectedImageUri = uri;
        selectedFileName = fallbackName;
        if (uploadButton != null) {
            uploadButton.setEnabled(!busy);
            uploadButton.setAlpha(busy ? 0.55f : 1f);
        }
        showSelectedImagePreview();
    }

    private void showSelectedImagePreview() {
        if (previewImage == null || chosenFileText == null || selectedImageUri == null) {
            return;
        }
        try {
            previewImage.setImageURI(null);
            previewImage.setImageURI(selectedImageUri);
            previewImage.setVisibility(View.VISIBLE);
            String name = selectedFileName;
            if (name == null || name.trim().isEmpty()) {
                name = selectedImageUri.getLastPathSegment();
            }
            chosenFileText.setText("已选择：" + (name == null ? "回单图片" : name));
            chosenFileText.setTextColor(Color.rgb(15, 125, 92));
        } catch (Exception exception) {
            Toast.makeText(this, "图片预览失败，请重新选择", Toast.LENGTH_LONG).show();
            selectedImageUri = null;
            previewImage.setVisibility(View.GONE);
        }
    }

    private void uploadSelectedReceipt() {
        if (busy || selectedOrder == null || selectedImageUri == null) {
            return;
        }
        final Order target = selectedOrder;
        final Uri image = selectedImageUri;
        final String originalNo = lastQueryNo;
        final int position = typeSpinner == null ? 0 : typeSpinner.getSelectedItemPosition();
        final String typeCode = TYPE_CODES[Math.max(0, Math.min(position, TYPE_CODES.length - 1))];

        setBusy(true, "正在上传回单…", Color.rgb(11, 103, 178));
        executor.execute(() -> {
            final boolean[] uploadRequestAccepted = {false};
            try {
                uploadRequestAccepted[0] = client.uploadReceipt(this, target, image, typeCode);
                List<Order> refreshed = client.queryOrders(originalNo);
                Order updated = null;
                for (Order candidate : refreshed) {
                    if (candidate.keyId.equals(target.keyId)) {
                        updated = candidate;
                        break;
                    }
                }
                final Order finalUpdated = updated;
                final List<Order> finalOrders = refreshed;
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setBusy(false, "", Color.rgb(11, 103, 178));
                    selectedImageUri = null;
                    selectedFileName = null;
                    orders.clear();
                    orders.addAll(finalOrders);
                    selectedOrder = finalUpdated;
                    renderResults();
                    renderUploadPanel();
                    if (finalUpdated != null && finalUpdated.hasUploadedImage()) {
                        statusText.setText("上传成功，服务器已确认图片状态为“已上传”");
                        statusText.setTextColor(Color.rgb(15, 125, 92));
                        Toast.makeText(this, "回单上传成功", Toast.LENGTH_LONG).show();
                    } else {
                        statusText.setText("上传请求已发送，但未能从订单列表确认“已上传”，请刷新核对");
                        statusText.setTextColor(Color.rgb(191, 117, 12));
                        Toast.makeText(this, "上传后状态待核对", Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception exception) {
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setBusy(false, "", Color.rgb(199, 53, 53));
                    if (exception instanceof OrderParser.SessionExpiredException) {
                        sessionExpired();
                        return;
                    }
                    String message = exception.getMessage() == null ? "上传失败" : exception.getMessage();
                    if (uploadRequestAccepted[0]) {
                        message = "上传请求已发送，但核对结果失败：" + message;
                    }
                    statusText.setText(message);
                    statusText.setTextColor(Color.rgb(199, 53, 53));
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void setBusy(boolean value, String message, int messageColor) {
        busy = value;
        if (scanButton != null) {
            scanButton.setEnabled(!value);
            scanButton.setAlpha(value ? 0.55f : 1f);
        }
        if (queryButton != null) {
            queryButton.setEnabled(!value);
            queryButton.setAlpha(value ? 0.55f : 1f);
        }
        if (orderInput != null) {
            orderInput.setEnabled(!value);
        }
        if (uploadButton != null) {
            uploadButton.setEnabled(!value && selectedImageUri != null);
            uploadButton.setAlpha(value || selectedImageUri == null ? 0.55f : 1f);
            if (value) {
                uploadButton.setText("正在上传…");
            } else {
                uploadButton.setText("上传回单");
            }
        }
        if (statusText != null) {
            statusText.setText(message == null ? "" : message);
            statusText.setTextColor(messageColor);
        }
    }

    private void sessionExpired() {
        client.clearSession();
        Toast.makeText(this, "登录已失效，请重新登录", Toast.LENGTH_LONG).show();
        returnToLogin();
    }

    private void logout() {
        if (busy) {
            return;
        }
        client.clearSession();
        returnToLogin();
    }

    private void returnToLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused != null) {
            InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            manager.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
        }
    }

    private MaterialCardView card() {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(Color.WHITE);
        card.setRadius(dp(20));
        card.setCardElevation(dp(1.5f));
        card.setStrokeColor(Color.rgb(224, 232, 240));
        card.setStrokeWidth(dp(1));
        return card;
    }

    private MaterialButton button(String label, int background, int foreground) {
        MaterialButton button = new MaterialButton(this);
        button.setText(label);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setTextColor(foreground);
        button.setBackgroundTintList(ColorStateList.valueOf(background));
        button.setCornerRadius(dp(14));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setPadding(dp(8), 0, dp(8), 0);
        return button;
    }

    private TextInputLayout outlined(EditText input) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        layout.setBoxBackgroundColor(Color.WHITE);
        layout.setBoxStrokeColor(Color.rgb(11, 103, 178));
        layout.setHintTextColor(ColorStateList.valueOf(Color.rgb(96, 112, 128)));
        layout.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return layout;
    }

    private TextView text(String value, int color, int sizeSp, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(sizeSp);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return view;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private LinearLayout.LayoutParams topParams(int topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(topDp);
        return params;
    }

    private LinearLayout.LayoutParams topParams(int topDp, int width, int height) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.topMargin = dp(topDp);
        return params;
    }

    private String show(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
