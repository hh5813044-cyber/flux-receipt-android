package com.flux.receipt;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LoginActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private EditText usernameInput;
    private EditText passwordInput;
    private MaterialButton loginButton;
    private MaterialButton webLoginButton;
    private TextView statusText;

    private final ActivityResultLauncher<Intent> webLoginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && TmsClient.getInstance().isLoggedIn()) {
                    openOrders();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (TmsClient.getInstance().isLoggedIn()) {
            openOrders();
            return;
        }
        setContentView(buildContent());
    }

    private android.view.View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.setBackgroundColor(Color.rgb(243, 246, 250));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(22), dp(28), dp(22), dp(30));
        scroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView mark = new TextView(this);
        mark.setText("FLUX");
        mark.setTextColor(Color.WHITE);
        mark.setTextSize(24);
        mark.setTypeface(null, android.graphics.Typeface.BOLD);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(rounded(Color.rgb(11, 103, 178), 18, 0));
        page.addView(mark, sized(92, 64, 0));

        TextView title = new TextView(this);
        title.setText("回单助手");
        title.setTextColor(Color.rgb(23, 33, 43));
        title.setTextSize(28);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        page.addView(title, sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 18));

        TextView subtitle = new TextView(this);
        subtitle.setText("扫码识别货主原单号，快速拍照并上传回单");
        subtitle.setTextColor(Color.rgb(96, 112, 128));
        subtitle.setTextSize(15);
        subtitle.setGravity(Gravity.CENTER);
        page.addView(subtitle, sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 8));

        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(Color.WHITE);
        card.setRadius(dp(20));
        card.setCardElevation(dp(2));
        card.setStrokeColor(Color.rgb(226, 233, 240));
        card.setStrokeWidth(dp(1));
        LinearLayout.LayoutParams cardParams = sized(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 28);
        page.addView(card, cardParams);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(22), dp(20), dp(20));
        card.addView(form);

        TextView formTitle = new TextView(this);
        formTitle.setText("登录 FLUX TMS");
        formTitle.setTextColor(Color.rgb(23, 33, 43));
        formTitle.setTextSize(21);
        formTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        form.addView(formTitle, sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0));

        TextView server = new TextView(this);
        server.setText("http://106.15.124.67:8080/fluxTms/");
        server.setTextColor(Color.rgb(96, 112, 128));
        server.setTextSize(13);
        form.addView(server, sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 6));

        usernameInput = new EditText(this);
        usernameInput.setHint("用户名");
        usernameInput.setSingleLine(true);
        usernameInput.setTextSize(17);
        usernameInput.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        form.addView(outlined(usernameInput), sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 20));

        passwordInput = new EditText(this);
        passwordInput.setHint("密码");
        passwordInput.setSingleLine(true);
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passwordInput.setTextSize(17);
        passwordInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        passwordInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                performNativeLogin();
                return true;
            }
            return false;
        });
        form.addView(outlined(passwordInput), sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 12));

        statusText = new TextView(this);
        statusText.setTextColor(Color.rgb(199, 53, 53));
        statusText.setTextSize(14);
        statusText.setVisibility(android.view.View.GONE);
        form.addView(statusText, sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 10));

        loginButton = new MaterialButton(this);
        loginButton.setText("登录");
        loginButton.setTextSize(16);
        loginButton.setAllCaps(false);
        loginButton.setTextColor(Color.WHITE);
        loginButton.setBackgroundTintList(ColorStateList.valueOf(Color.rgb(11, 103, 178)));
        loginButton.setCornerRadius(dp(14));
        loginButton.setOnClickListener(view -> performNativeLogin());
        form.addView(loginButton, sized(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 18));

        TextView divider = new TextView(this);
        divider.setText("或");
        divider.setTextColor(Color.rgb(133, 145, 156));
        divider.setGravity(Gravity.CENTER);
        form.addView(divider, sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 15));

        webLoginButton = new MaterialButton(this);
        webLoginButton.setText("使用网页登录");
        webLoginButton.setTextSize(15);
        webLoginButton.setAllCaps(false);
        webLoginButton.setTextColor(Color.rgb(11, 103, 178));
        webLoginButton.setBackgroundTintList(ColorStateList.valueOf(Color.rgb(232, 243, 251)));
        webLoginButton.setCornerRadius(dp(14));
        webLoginButton.setOnClickListener(view ->
                webLoginLauncher.launch(new Intent(this, WebLoginActivity.class)));
        form.addView(webLoginButton, sized(ViewGroup.LayoutParams.MATCH_PARENT, dp(50), 0));

        TextView note = new TextView(this);
        note.setText("密码仅用于本次登录请求，不会保存在手机中。\n若直接登录遇到验证码或账号提示，可使用网页登录。");
        note.setTextColor(Color.rgb(96, 112, 128));
        note.setTextSize(13);
        note.setGravity(Gravity.CENTER);
        note.setLineSpacing(dp(3), 1f);
        page.addView(note, sized(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 20));

        return scroll;
    }

    private void performNativeLogin() {
        String username = OrderParser.normalizeInput(usernameInput.getText().toString());
        String password = passwordInput.getText().toString();
        if (username.isEmpty()) {
            showError("请输入用户名");
            return;
        }
        if (password.isEmpty()) {
            showError("请输入密码");
            return;
        }

        setBusy(true, "正在登录…");
        executor.execute(() -> {
            try {
                TmsClient.getInstance().login(username, password);
                runOnUiThread(() -> {
                    if (!isFinishing()) {
                        setBusy(false, "");
                        openOrders();
                    }
                });
            } catch (Exception exception) {
                runOnUiThread(() -> {
                    if (!isFinishing()) {
                        setBusy(false, "");
                        showError(exception.getMessage() == null
                                ? "登录失败，请稍后重试" : exception.getMessage());
                    }
                });
            }
        });
    }

    private void setBusy(boolean busy, String message) {
        loginButton.setEnabled(!busy);
        webLoginButton.setEnabled(!busy);
        usernameInput.setEnabled(!busy);
        passwordInput.setEnabled(!busy);
        loginButton.setText(busy ? message : "登录");
    }

    private void showError(String message) {
        statusText.setText(message);
        statusText.setVisibility(android.view.View.VISIBLE);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void openOrders() {
        passwordInput.setText("");
        startActivity(new Intent(this, OrderActivity.class));
        finish();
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

    private android.graphics.drawable.GradientDrawable rounded(int color, int radiusDp, int strokeDp) {
        android.graphics.drawable.GradientDrawable drawable =
                new android.graphics.drawable.GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            drawable.setStroke(dp(strokeDp), Color.rgb(11, 103, 178));
        }
        return drawable;
    }

    private LinearLayout.LayoutParams sized(int width, int height, int topMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.topMargin = dp(topMarginDp);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
