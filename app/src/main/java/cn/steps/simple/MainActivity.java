package cn.steps.simple;

import android.app.*;
import android.animation.ValueAnimator;
import android.view.animation.DecelerateInterpolator;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.app.DownloadManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.text.method.PasswordTransformationMethod;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.net.SocketTimeoutException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private final int blue = Color.rgb(255,121,0), ink = Color.rgb(37,42,49), muted = Color.rgb(138,144,153), surface = Color.rgb(245,246,248);
    private EditText account, password, steps;
    private TextView stepsValue, updateStatus, lastSubmittedView;
    private ValueAnimator stepValueAnimator;
    private int displayedSteps = 15570;
    private int lastSubmittedSteps = -1;
    private SeekBar stepSlider;
    private Button updateButton;
    private static final int MAX_STEPS = 98800;
    private long updateDownloadId = -1;
    private Uri pendingUpdateUri;
    private ImageButton eye;
    private boolean passwordVisible=false;
    private TextView result, resultTitle;
    private SubmitIndicator submitIndicator;
    private CardPanel cardPanel;
    private QuotePanel quotePanel;
    private Button submit, clear;
    private CheckBox remember;
    private Vault vault;
    private TextView membershipTitle, membershipDetail;
    private Button checkExpiry;
    private boolean checkingExpiry;
    private String checkedAccount = "", alerted = "";
    private Membership membership;
    private long lastCheck;
    private final Runnable expiryTick = new Runnable() {
        public void run() { renderMembership(); main.postDelayed(this, 60000); }
    };
    private boolean busy = false;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable bg(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView v = new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color); v.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        if (bold) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD)); return v;
    }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private void add(LinearLayout parent, View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(top); parent.addView(v, p);
    }
    private EditText input(String hint, int type) {
        EditText e = new EditText(this); e.setSingleLine(true); e.setTextSize(16); e.setTextColor(ink);
        e.setHintTextColor(muted); e.setHint(hint); e.setInputType(type); e.setPadding(dp(16),dp(12),dp(16),dp(12));
        e.setBackground(bg(Color.rgb(243,244,246),14)); e.setMinHeight(dp(54));
        if (Build.VERSION.SDK_INT >= 26) e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return e;
    }
    private void label(LinearLayout l, String s) { add(l, text(s,13,muted,true),18); }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(surface);
        getWindow().setNavigationBarColor(surface);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        vault = new Vault(this);
        updateDownloadId=getPreferences(MODE_PRIVATE).getLong("update_download_id",-1);
        IntentFilter downloadFilter=new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(downloadReceiver,downloadFilter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(downloadReceiver,downloadFilter);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        scroll.setBackgroundColor(surface);
        LinearLayout root = column(); root.setPadding(dp(18),dp(14),dp(18),dp(24)); root.setBackgroundColor(surface); scroll.addView(root);
        scroll.setOnApplyWindowInsetsListener((v,insets)-> {
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        setContentView(scroll);
        // Header: branded hero area inspired by the approved visual mockup.
        LinearLayout hero = new LinearLayout(this);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, -2);
        heroParams.bottomMargin = dp(18);
        root.addView(hero, heroParams);
        TextView mark = text("👣", 32, Color.WHITE, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(bg(blue, 20));
        mark.setElevation(dp(3));
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(dp(64), dp(64));
        markParams.rightMargin = dp(14);
        hero.addView(mark, markParams);
        LinearLayout heroCopy = column();
        hero.addView(heroCopy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView appTitle = text("步数助手", 25, ink, true);
        add(heroCopy, appTitle, 0);
        TextView heroTitle = text("轻松同步每一步", 17, muted, false);
        add(heroCopy, heroTitle, 3);
        TextView heroSubtitle = text("设置目标步数，点击即可提交", 12, muted, false);
        add(heroCopy, heroSubtitle, 5);

        // Account card.
        LinearLayout accountCard = column();
        accountCard.setBackground(bg(Color.WHITE, 22));
        accountCard.setElevation(dp(2));
        accountCard.setPadding(dp(18), dp(16), dp(18), dp(18));
        add(root, accountCard, 0);
        TextView accountHeading = text("👤  账号信息", 17, ink, true);
        add(accountCard, accountHeading, 0);
        label(accountCard, "Zepp 账号");
        account = input("邮箱 / 手机号", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        add(accountCard, account, 7);
        label(accountCard, "密码");
        FrameLayout passrow = new FrameLayout(this);
        passrow.setBackground(bg(Color.rgb(247,247,249), 16));
        password = input("请输入密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setBackgroundColor(Color.TRANSPARENT);
        password.setPadding(dp(16), dp(12), dp(60), dp(12));
        password.setTransformationMethod(PasswordTransformationMethod.getInstance());
        passrow.addView(password, new FrameLayout.LayoutParams(-1, -2));
        eye = new ImageButton(this);
        eye.setImageDrawable(new EyeDrawable(false));
        eye.setContentDescription("显示密码");
        eye.setPadding(dp(12), dp(12), dp(12), dp(12));
        eye.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(Color.rgb(218,225,235)), null, bg(Color.WHITE, 24)));
        FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.CENTER_VERTICAL);
        ep.rightMargin = dp(4);
        passrow.addView(eye, ep);
        eye.setOnClickListener(v -> setPasswordVisible(!passwordVisible));
        add(accountCard, passrow, 7);
        TextView privacyNote = text("账号密码仅在提交或兑换时发送至服务网站。", 11, muted, false);
        add(accountCard, privacyNote, 8);

        // Main step goal card.
        LinearLayout stepCard = column();
        stepCard.setBackground(bg(Color.WHITE, 22));
        stepCard.setElevation(dp(2));
        stepCard.setPadding(dp(18), dp(16), dp(18), dp(18));
        add(root, stepCard, 14);
        LinearLayout stepHeading = new LinearLayout(this);
        stepHeading.setGravity(Gravity.CENTER_VERTICAL);
        TextView stepHeadingText = text("👟  目标步数", 17, ink, true);
        stepHeading.addView(stepHeadingText, new LinearLayout.LayoutParams(0, -2, 1));
        lastSubmittedView = text("", 11, blue, true);
        lastSubmittedView.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        lastSubmittedView.setSingleLine(true);
        lastSubmittedView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        lastSubmittedView.setBackground(bg(Color.rgb(255,241,232), 16));
        lastSubmittedView.setPadding(dp(10), dp(5), dp(10), dp(5));
        stepHeading.addView(lastSubmittedView);
        add(stepCard, stepHeading, 0);
        steps = input("手动输入步数（0–98,800）", InputType.TYPE_CLASS_NUMBER);
        steps.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5)});
        steps.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        steps.setSelectAllOnFocus(false);
        stepsValue = text("15,570 步", 34, blue, true);
        stepsValue.setGravity(Gravity.CENTER);
        add(stepCard, stepsValue, 2);
        add(stepCard, steps, 8);
        stepSlider = new SeekBar(this);
        stepSlider.setMax(MAX_STEPS);
        stepSlider.setProgressTintList(android.content.res.ColorStateList.valueOf(blue));
        stepSlider.setThumbTintList(android.content.res.ColorStateList.valueOf(blue));
        stepSlider.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(255,225,207)));
        stepSlider.setMinHeight(dp(72));
        stepSlider.setMinimumHeight(dp(72));
        stepSlider.setPadding(dp(8), dp(20), dp(8), dp(20));
        stepSlider.setClickable(true);
        stepSlider.setFocusable(true);
        stepSlider.setThumbOffset(dp(14));
        stepSlider.setSplitTrack(false);
        GradientDrawable roundThumb = new GradientDrawable();
        roundThumb.setShape(GradientDrawable.OVAL);
        roundThumb.setColor(blue);
        roundThumb.setSize(dp(28), dp(28));
        stepSlider.setThumb(roundThumb);
        GradientDrawable trackBg = bg(Color.rgb(255,228,211), 8);
        GradientDrawable trackFg = bg(blue, 8);
        android.graphics.drawable.ClipDrawable clipped = new android.graphics.drawable.ClipDrawable(trackFg, Gravity.LEFT, android.graphics.drawable.ClipDrawable.HORIZONTAL);
        android.graphics.drawable.LayerDrawable track = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{trackBg, clipped});
        track.setId(0, android.R.id.background);
        track.setId(1, android.R.id.progress);
        stepSlider.setProgressDrawable(track);
        add(stepCard, stepSlider, 2);
        TextView rangeHint = text("0 – 98,800 步   ·   可自由调整", 12, muted, false);
        rangeHint.setGravity(Gravity.CENTER);
        add(stepCard, rangeHint, 0);
        stepSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int value = Math.max(0, Math.min(MAX_STEPS, progress));
                String valueText = Integer.toString(value);
                if (!valueText.contentEquals(steps.getText())) steps.setText(valueText);
                steps.setError(null);
                if (fromUser) animateStepValue(value);
                else { displayedSteps = value; stepsValue.setText(String.format(Locale.CHINA, "%,d 步", value)); }
            }
            public void onStartTrackingTouch(SeekBar bar) { bar.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
            public void onStopTrackingTouch(SeekBar bar) { bar.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); }
        });
        steps.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable value) {
                String raw = value.toString().trim();
                if (raw.isEmpty()) { steps.setError(null); return; }
                try {
                    int number = Integer.parseInt(raw);
                    if (number > MAX_STEPS) { steps.setError("最多输入 98,800 步"); return; }
                    steps.setError(null);
                    if (stepSlider.getProgress() != number) stepSlider.setProgress(number);
                    if (stepValueAnimator != null) stepValueAnimator.cancel();
                    displayedSteps = number;
                    stepsValue.setText(String.format(Locale.CHINA, "%,d 步", number));
                } catch (NumberFormatException e) {
                    steps.setError("请输入有效步数");
                }
            }
        });
        steps.setOnFocusChangeListener((view, focused) -> {
            if (!focused) {
                String raw = steps.getText().toString().trim();
                try {
                    int number = Integer.parseInt(raw);
                    if (number < 0 || number > MAX_STEPS) throw new NumberFormatException();
                    configureStepSlider(number);
                } catch (NumberFormatException e) {
                    steps.setError(null);
                    configureStepSlider(stepSlider.getProgress());
                }
            }
        });
        remember = new CheckBox(this);
        remember.setText("加密记住账号和密码");
        remember.setTextSize(13);
        remember.setTextColor(muted);
        add(stepCard, remember, 8);
        remember.setOnCheckedChangeListener((v, checked) -> { if (!checked) vault.clear(); });
        submit = new Button(this);
        submit.setText("立即提交");
        submit.setTextSize(17);
        submit.setTextColor(Color.WHITE);
        submit.setAllCaps(false);
        submit.setBackground(bg(blue, 16));
        submit.setElevation(dp(2));
        submit.setMinHeight(dp(58));
        add(stepCard, submit, 10);
        submit.setOnClickListener(v -> startSubmit());

        // Card inventory and membership validity share one visual row on normal phones.
        // Responsive service cards: stacked on phones, side-by-side only when there is real room.
        LinearLayout servicesRow = new LinearLayout(this);
        servicesRow.setOrientation(LinearLayout.VERTICAL);
        servicesRow.setGravity(Gravity.TOP);
        add(root, servicesRow, 14);
        cardPanel = new CardPanel(this, key -> showRedemption(key));
        LinearLayout.LayoutParams cardPanelParams = new LinearLayout.LayoutParams(-1, -2);
        servicesRow.addView(cardPanel, cardPanelParams);

        LinearLayout membershipCard = column();
        membershipCard.setBackground(bg(Color.WHITE, 22));
        membershipCard.setElevation(dp(1));
        membershipCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams membershipCardParams = new LinearLayout.LayoutParams(-1, -2);
        membershipCardParams.topMargin = dp(14);
        servicesRow.addView(membershipCard, membershipCardParams);
        servicesRow.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int available = right - left;
            boolean wide = available >= dp(520);
            int wantedOrientation = wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL;
            if (servicesRow.getOrientation() != wantedOrientation) servicesRow.setOrientation(wantedOrientation);
            LinearLayout.LayoutParams cards = (LinearLayout.LayoutParams) cardPanel.getLayoutParams();
            LinearLayout.LayoutParams validity = (LinearLayout.LayoutParams) membershipCard.getLayoutParams();
            int cardWidth = wide ? 0 : -1, cardRight = wide ? dp(8) : 0;
            int validityWidth = wide ? 0 : -1, validityTop = wide ? 0 : dp(14), validityLeft = wide ? dp(8) : 0;
            float cardWeight = wide ? 1f : 0f, validityWeight = wide ? 1f : 0f;
            boolean cardChanged = cards.width != cardWidth || cards.weight != cardWeight || cards.rightMargin != cardRight;
            boolean validityChanged = validity.width != validityWidth || validity.weight != validityWeight || validity.topMargin != validityTop || validity.leftMargin != validityLeft;
            if (cardChanged) { cards.width = cardWidth; cards.weight = cardWeight; cards.rightMargin = cardRight; cards.bottomMargin = 0; cardPanel.setLayoutParams(cards); }
            if (validityChanged) { validity.width = validityWidth; validity.weight = validityWeight; validity.topMargin = validityTop; validity.leftMargin = validityLeft; membershipCard.setLayoutParams(validity); }
        });
        membershipTitle = text("🛡️  卡密有效期", 16, ink, true);
        membershipDetail = text("查询账号已兑换的会员权益，到期检查无需密码。", 12, muted, false);
        membershipDetail.setLineSpacing(dp(3), 1f);
        add(membershipCard, membershipTitle, 0);
        add(membershipCard, membershipDetail, 8);
        checkExpiry = new Button(this);
        checkExpiry.setText("重新检查");
        checkExpiry.setTextColor(blue);
        checkExpiry.setTextSize(12);
        checkExpiry.setAllCaps(false);
        checkExpiry.setBackground(bg(Color.rgb(255,241,232), 18));
        checkExpiry.setMinHeight(0);
        checkExpiry.setMinimumHeight(0);
        checkExpiry.setPadding(dp(8), 0, dp(8), 0);
        LinearLayout expiryActions = new LinearLayout(this);
        expiryActions.setGravity(Gravity.CENTER);
        FrameLayout expiryTouch = new FrameLayout(this);
        expiryTouch.addView(checkExpiry, new FrameLayout.LayoutParams(-1, dp(38), Gravity.CENTER));
        expiryTouch.setOnClickListener(v -> checkMembership(true));
        expiryActions.addView(expiryTouch, new LinearLayout.LayoutParams(-1, dp(44)));
        checkExpiry.setOnClickListener(v -> checkMembership(true));
        add(membershipCard, expiryActions, 10);

        account.setOnFocusChangeListener((v, hasFocus) -> { if (!hasFocus) checkMembership(false); });
        account.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int f) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                membership = null; checkedAccount = ""; lastCheck = 0; renderMembership();
            }
            public void afterTextChanged(Editable e) {}
        });

        // Submission / redemption feedback.
        LinearLayout status = column();
        status.setBackground(bg(Color.WHITE, 20));
        status.setElevation(dp(1));
        status.setPadding(dp(16), dp(14), dp(16), dp(14));
        add(root, status, 14);
        resultTitle = text("等待提交", 15, ink, true);
        result = text("首次填写账号密码后，点击“立即提交”。", 13, muted, false);
        result.setLineSpacing(dp(4), 1);
        LinearLayout statusHeader = new LinearLayout(this);
        statusHeader.setGravity(Gravity.CENTER_VERTICAL);
        submitIndicator = new SubmitIndicator(this);
        submitIndicator.setVisibility(View.GONE);
        LinearLayout.LayoutParams indicatorParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        indicatorParams.rightMargin = dp(10);
        statusHeader.addView(submitIndicator, indicatorParams);
        statusHeader.addView(resultTitle, new LinearLayout.LayoutParams(0, -2, 1));
        add(status, statusHeader, 0);
        add(status, result, 7);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        clear = new Button(this);
        clear.setText("清除保存的账号");
        clear.setTextSize(13);
        clear.setAllCaps(false);
        clear.setTextColor(blue);
        clear.setMinHeight(0);
        clear.setMinimumHeight(0);
        clear.setPadding(dp(18), 0, dp(18), 0);
        clear.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(Color.rgb(255,214,190)),
            bg(Color.rgb(255,241,232), 22), bg(Color.WHITE, 22)));
        LinearLayout clearWrap = new LinearLayout(this);
        clearWrap.setGravity(Gravity.CENTER);
        FrameLayout clearFrame = new FrameLayout(this);
        clearFrame.addView(clear, new FrameLayout.LayoutParams(dp(200), dp(44), Gravity.CENTER));
        clearWrap.addView(clearFrame, new LinearLayout.LayoutParams(-1, dp(52)));
        add(root, clearWrap, 12);
        clear.setOnClickListener(v -> {
            submitIndicator.pause(); submitIndicator.setVisibility(View.GONE);
            vault.clear(); remember.setChecked(false); account.setText(""); password.setText("");
            resultTitle.setText("已清除"); result.setText("本机保存的账号密码已删除。");
        });

        quotePanel = new QuotePanel(this);
        add(root, quotePanel, 16);
        LinearLayout updateCard = column();
        updateCard.setGravity(Gravity.CENTER_HORIZONTAL);
        updateCard.setPadding(dp(8), dp(4), dp(8), dp(4));
        add(root, updateCard, 14);
        updateStatus = text("", 11, muted, false);
        updateStatus.setGravity(Gravity.CENTER);
        updateStatus.setVisibility(View.GONE);
        updateButton = new Button(this);
        updateButton.setAllCaps(false);
        updateButton.setTextColor(ink);
        updateButton.setGravity(Gravity.CENTER);
        updateButton.setMinHeight(0);
        updateButton.setMinimumHeight(0);
        updateButton.setPadding(dp(14), dp(4), dp(14), dp(4));
        updateButton.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(Color.rgb(255,214,190)), bg(Color.WHITE, 20), bg(Color.WHITE, 20)));
        LinearLayout.LayoutParams updateParams = new LinearLayout.LayoutParams(dp(190), dp(44));
        updateParams.gravity = Gravity.CENTER_HORIZONTAL;
        updateCard.addView(updateButton, updateParams);
        setUpdateButtonLabel("检查更新");
        updateCard.addView(updateStatus, new LinearLayout.LayoutParams(-1, dp(22)));
        updateButton.setOnClickListener(v -> checkForUpdates());
        TextView developer = text("开发者 · @π", 11, muted, false);
        developer.setGravity(Gravity.CENTER);
        add(root, developer, 8);
        android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);
        int savedSteps=prefs.getInt("steps",15570);
        lastSubmittedSteps=prefs.getInt("last_submitted_steps",-1);
        configureStepSlider(savedSteps);
        renderLastSubmittedSteps();
        try { JSONObject saved=vault.load();if(saved!=null){account.setText(saved.optString("account"));password.setText(saved.optString("password"));remember.setChecked(true);} }
        catch(Exception e){vault.clear();result.setText("保存的信息无法解密，请重新输入。");}
    }

    private void renderLastSubmittedSteps() {
        if (lastSubmittedView == null) return;
        if (lastSubmittedSteps < 0) {
            lastSubmittedView.setText("");
            lastSubmittedView.setVisibility(View.GONE);
        } else {
            lastSubmittedView.setVisibility(View.VISIBLE);
            lastSubmittedView.setText("上次提交：" + String.format(Locale.CHINA, "%,d", lastSubmittedSteps) + " 步");
        }
    }

    private void animateStepValue(int target) {
        if(stepValueAnimator!=null)stepValueAnimator.cancel();
        int start=displayedSteps;
        stepValueAnimator=ValueAnimator.ofInt(start,target);
        stepValueAnimator.setDuration(140);
        stepValueAnimator.setInterpolator(new DecelerateInterpolator());
        stepValueAnimator.addUpdateListener(a->{
            displayedSteps=(Integer)a.getAnimatedValue();
            stepsValue.setText(String.format(Locale.CHINA,"%,d 步",displayedSteps));
        });
        stepValueAnimator.start();
    }

    private void configureStepSlider(int selected) {
        int value=Math.max(0,Math.min(MAX_STEPS,selected));
        String valueText=Integer.toString(value);
        if (!valueText.contentEquals(steps.getText())) steps.setText(valueText);
        steps.setError(null);
        displayedSteps=value; stepsValue.setText(String.format(Locale.CHINA,"%,d 步",value));
        stepSlider.setMax(MAX_STEPS);
        stepSlider.setProgress(value);
    }
    private String getVersionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(),0).versionName; }
        catch(Exception e) { return "未知"; }
    }
    private int compareVersions(String a,String b) {
        String[] x=a.replaceFirst("^[vV]","").split("\\."), y=b.replaceFirst("^[vV]","").split("\\.");
        for(int i=0;i<Math.max(x.length,y.length);i++){
            int p=i<x.length?parseVersionPart(x[i]):0, q=i<y.length?parseVersionPart(y[i]):0;
            if(p!=q)return Integer.compare(p,q);
        }
        return 0;
    }
    private int parseVersionPart(String value) {
        String digits=value.replaceAll("[^0-9].*$","");
        try{return Integer.parseInt(digits);}catch(Exception e){return 0;}
    }
    private void setUpdateButtonLabel(String title) {
        updateButton.setText(title + " · v" + getVersionName());
        updateButton.setTextSize(13);
        updateButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }
    private void checkForUpdates() {
        if(busy||updateButton==null)return;
        updateButton.setEnabled(false);updateButton.setText("正在检查…");updateStatus.setText("正在查询最新正式版");
        worker.execute(()->{
            String tag=null,apk=null,error=null;
            HttpURLConnection connection=null;
            try{
                connection=(HttpURLConnection)new URL("https://api.github.com/repos/lyz10-26/StepSubmit/releases/latest").openConnection();
                connection.setConnectTimeout(12000);connection.setReadTimeout(15000);
                connection.setRequestProperty("Accept","application/vnd.github+json");connection.setRequestProperty("User-Agent","StepSubmit-Android");
                int code=connection.getResponseCode();if(code<200||code>=300)throw new java.io.IOException("GitHub 返回 HTTP "+code);
                ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=connection.getInputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>262144)throw new java.io.IOException("更新信息过大");out.write(buf,0,n);}}
                JSONObject release=new JSONObject(out.toString("UTF-8"));tag=release.optString("tag_name","");
                org.json.JSONArray assets=release.optJSONArray("assets");
                if(assets!=null)for(int i=0;i<assets.length();i++){JSONObject asset=assets.optJSONObject(i);if(asset!=null&&asset.optString("name","").toLowerCase(Locale.ROOT).endsWith(".apk")){apk=asset.optString("browser_download_url","");break;}}
                if(tag.isEmpty()||apk.isEmpty())throw new java.io.IOException("最新 Release 未找到 APK 安装包");
            }catch(Exception e){error="检查更新失败："+(e.getMessage()==null?"网络异常":e.getMessage());}
            finally{if(connection!=null)connection.disconnect();}
            final String latest=tag,download=apk,failure=error;
            main.post(()->{
                if(isFinishing()||isDestroyed())return;
                updateButton.setEnabled(true);setUpdateButtonLabel("检查更新");
                if(failure!=null){updateStatus.setText(failure);return;}
                String current=getVersionName();
                if(compareVersions(latest,current)<=0){updateStatus.setText("");Toast.makeText(this,"当前已是最新版本 v"+current,Toast.LENGTH_SHORT).show();}
                else{updateStatus.setText("发现新版本 "+latest);new AlertDialog.Builder(this).setTitle("发现新版本 "+latest).setMessage("是否下载并安装更新？建议在 Wi-Fi 环境下进行。").setNegativeButton("稍后",null).setPositiveButton("下载并安装",(d,w)->downloadUpdate(download,latest)).show();}
            });
        });
    }
    private void downloadUpdate(String url,String version) {
        try{
            DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
            DownloadManager.Request request=new DownloadManager.Request(Uri.parse(url));
            request.setTitle("步数助手 "+version);request.setDescription("正在下载更新包…");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);request.setAllowedOverRoaming(false);
            updateDownloadId=manager.enqueue(request);
            getPreferences(MODE_PRIVATE).edit().putLong("update_download_id",updateDownloadId).apply();
            updateStatus.setText("已开始下载，完成后将提示安装。");
            Toast.makeText(this,"已开始下载更新",Toast.LENGTH_SHORT).show();
        }catch(Exception e){updateStatus.setText("无法启动下载："+e.getMessage());}
    }
    private final BroadcastReceiver downloadReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            long id=intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID,-1);
            if(id!=updateDownloadId)return;
            DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
            Uri uri=manager.getUriForDownloadedFile(id);
            if(uri==null){updateStatus.setText("更新包下载失败，请重新检查更新。");return;}
            installUpdate(uri);
        }
    };
    private void installUpdate(Uri uri) {
        if(Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){
            pendingUpdateUri=uri;
            new AlertDialog.Builder(this).setTitle("允许安装未知应用").setMessage("请允许步数助手安装本次下载的更新包，然后返回应用继续安装。")
                .setNegativeButton("取消",null).setPositiveButton("去设置",(d,w)->{
                    Intent settings=new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()));
                    startActivity(settings);
                }).show();return;
        }
        try{
            Intent install=new Intent(Intent.ACTION_VIEW);install.setDataAndType(uri,"application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(install);
        }catch(Exception e){updateStatus.setText("无法打开安装程序，请从下载通知中手动安装。");}
    }

    private void setPasswordVisible(boolean visible) {
        passwordVisible=visible;
        int start=password.getSelectionStart(),end=password.getSelectionEnd();
        password.setTransformationMethod(visible?null:PasswordTransformationMethod.getInstance());
        if(start>=0&&end>=0)password.setSelection(Math.min(start,password.length()),Math.min(end,password.length()));
        eye.setImageDrawable(new EyeDrawable(visible));eye.setContentDescription(visible?"隐藏密码":"显示密码");
    }
    private void showRedemption(String initialCard) {
        if(busy)return;
        final String user=account.getText().toString().trim(),pass=password.getText().toString();
        if(user.isEmpty()||pass.isEmpty()){
            resultTitle.setText("请先填写账号密码");result.setText("兑换使用上方 Zepp 账号和密码，请确认账号后再兑换。");return;
        }
        LinearLayout content=column();content.setPadding(dp(24),dp(8),dp(24),dp(8));
        TextView explanation=text("兑换至："+user+"\n卡密与账号密码将发送至 zepp.net.cn。",13,muted,false);
        explanation.setLineSpacing(dp(3),1);add(content,explanation,0);
        EditText card=input("输入或粘贴卡密",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        card.setTransformationMethod(PasswordTransformationMethod.getInstance());card.setText(initialCard);
        card.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2048)});add(content,card,18);
        add(content,text("点击兑换后自动刷新有效期。卡密仅用于本次请求。",12,muted,false),12);
        TextView dialogStatus=text("",13,muted,false);dialogStatus.setVisibility(View.GONE);add(content,dialogStatus,12);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("兑换卡密").setView(content)
            .setNegativeButton("取消",null).setPositiveButton("立即兑换",null).create();
        dialog.setOnDismissListener(d->card.setText(""));
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            final String key=Redemption.normalize(card.getText().toString());
            try{Redemption.form(user,pass,key);}catch(Exception e){card.setError(e.getMessage());return;}
            InputMethodManager keyboard=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            keyboard.hideSoftInputFromWindow(card.getWindowToken(),0);
            dialogStatus.setVisibility(View.GONE);
            submitIndicator.pause();submitIndicator.setVisibility(View.GONE);
            setBusy(true);submit.setText("正在兑换…");card.setEnabled(false);dialog.setCancelable(false);dialog.setCanceledOnTouchOutside(false);
            Button positive=dialog.getButton(AlertDialog.BUTTON_POSITIVE);positive.setEnabled(false);positive.setText("正在兑换…");
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            worker.execute(()->{
                boolean success=false;String detail;
                try{JSONObject response=ApiClient.redeem(user,pass,key);success=Redemption.accepted(response);
                    detail=response.optString("msg","").trim().isEmpty()?(success?"兑换成功，正在刷新有效期。":"服务未返回错误说明，请核实有效期。"):redact(StepProtocol.message(response).replace(key,"[卡密已隐藏]"),user,pass);}
                catch(SocketTimeoutException e){detail="兑换结果暂不确定。请先检查有效期或到原网站核实，再决定是否重试。";}
                catch(Exception e){detail="兑换连接或响应异常。请先检查有效期，确认结果后再决定是否重试。";}
                final boolean ok=success;final String message=detail;
                main.post(()->{
                    if(isFinishing()||isDestroyed())return;
                    setBusy(false);resultTitle.setText(ok?"兑换成功":"兑换未确认成功");result.setText(message);
                    if(ok){dialog.dismiss();cardPanel.refresh(true);checkedAccount="";lastCheck=0;checkMembership(true);}
                    else{card.setEnabled(true);dialog.setCancelable(true);dialog.setCanceledOnTouchOutside(true);
                        positive.setEnabled(true);positive.setText("重试兑换");dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                        dialogStatus.setText(message);dialogStatus.setVisibility(View.VISIBLE);}
                });
            });
        }));
        dialog.show();
    }
    private void setBusy(boolean active) {
        busy=active;submit.setEnabled(!active);submit.setText(active?"正在提交…":"立即提交");account.setEnabled(!active);password.setEnabled(!active);steps.setEnabled(!active);stepSlider.setEnabled(!active);eye.setEnabled(!active);remember.setEnabled(!active);clear.setEnabled(!active);
    }
    private String redact(String s,String user,String pass) {
        if(!pass.isEmpty())s=s.replace(pass,"[密码已隐藏]");if(!user.isEmpty())s=s.replace(user,"[账号已隐藏]");return s.length()>1200?s.substring(0,1200):s;
    }
    private void startSubmit() {
        if(busy)return;
        submitIndicator.pause();submitIndicator.setVisibility(View.GONE);
        final String user=account.getText().toString().trim(), pass=password.getText().toString(); final int n;
        try { n=StepProtocol.validate(user,pass,steps.getText().toString()); }
        catch(IllegalArgumentException e){resultTitle.setText("请检查输入");result.setText(e.getMessage());return;}
        try{if(remember.isChecked())vault.save(user,pass);else vault.clear();}
        catch(Exception e){resultTitle.setText("无法加密保存");result.setText("请取消记住密码后重试。");return;}
        configureStepSlider(n);
        InputMethodManager keyboard=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);keyboard.hideSoftInputFromWindow(steps.getWindowToken(),0);
        setBusy(true);submitIndicator.resume();submitIndicator.showState(SubmitIndicator.LOADING);resultTitle.setText("正在连接服务");result.setText("正在提交 "+n+" 步，请勿重复操作。");
        worker.execute(()->{
            String title, detail; int feedback=SubmitIndicator.UNKNOWN;
            try {JSONObject body=ApiClient.submit(user,pass,n);
                String code=body.optString("code","");
                boolean ok=StepProtocol.accepted(body);
                boolean wechatBindingReminder="203".equals(code);
                // A 203 reminder must not interrupt the app's local completion path.
                // Keep the remote result unconfirmed; never label it as a successful step sync.
                feedback=ok?SubmitIndicator.ACCEPTED:(wechatBindingReminder?SubmitIndicator.UNKNOWN:SubmitIndicator.ERROR);
                title=ok?"服务已接受请求":(wechatBindingReminder?"已跳过微信绑定提醒":"提交未成功");
                detail=wechatBindingReminder
                    ? "已忽略微信绑定提醒，并继续执行本地后续流程（状态刷新、有效期检查）。\n服务端尚未确认步数提交成功，请打开微信运动核实实际同步结果。"
                    : redact(StepProtocol.message(body),user,pass)+"\n返回码："+code;
                if(ok)detail+="\n请打开微信运动确认实际同步结果。";
            }catch(SocketTimeoutException e){title="请求超时";detail="服务端响应超时，暂时无法确认处理结果。请勿连续点击，稍后刷新状态再判断。";}
            catch(javax.net.ssl.SSLException e){title="安全连接失败";detail="请检查网络、系统时间和服务证书后重试。";}
            catch(Exception e){title="连接或响应异常";detail=redact(e.getMessage()==null?"未收到可识别的服务端响应，请检查网络后重试。":e.getMessage(),user,pass);}
            final String t=title,d=detail; final int outcome=feedback; final boolean accepted=feedback==SubmitIndicator.ACCEPTED; main.post(()->{if(isFinishing()||isDestroyed())return;setBusy(false);submitIndicator.showState(outcome);if(accepted){
                    lastSubmittedSteps=n;
                    getPreferences(MODE_PRIVATE).edit().putInt("steps",n).putInt("last_submitted_steps",n).apply();
                    renderLastSubmittedSteps();
                }checkMembership(true);resultTitle.setText(t);result.setText(d+"\n"+new SimpleDateFormat("HH:mm:ss",Locale.CHINA).format(new Date()));});
        });
    }
    private void checkMembership(boolean force) {
        final String user=account.getText().toString().trim();
        if(user.isEmpty()) { if(force)membershipDetail.setText("请先填写 Zepp 账号，无需填写密码。"); return; }
        if(checkingExpiry || (!force && user.equals(checkedAccount) && SystemClock.elapsedRealtime()-lastCheck<60000))return;
        checkingExpiry=true; checkExpiry.setEnabled(false); checkExpiry.setText("正在检查…");
        membershipTitle.setText("正在查询有效期"); membershipDetail.setText("正在读取账号已兑换的权益…");
        worker.execute(()->{
            Membership found=null; String error=null;
            try { found=Membership.parse(ApiClient.checkMembership(user)); }
            catch(Exception e) { error="查询失败，请检查网络后重试。有效期暂时无法确认。"; }
            final Membership value=found; final String message=error;
            main.post(()->{
                if(isFinishing()||isDestroyed())return;
                checkingExpiry=false;checkExpiry.setEnabled(true);checkExpiry.setText("重新检查");
                if(!user.equals(account.getText().toString().trim())) { renderMembership(); checkMembership(false); return; }
                membership=value;checkedAccount=user;lastCheck=SystemClock.elapsedRealtime();
                if(message!=null){membershipTitle.setText("暂时无法查询");membershipDetail.setText(message);}
                else renderMembership();
            });
        });
    }
    private void renderMembership() {
        if(membershipTitle==null || checkingExpiry)return;
        if(membership==null){
            if(checkedAccount.isEmpty()){membershipTitle.setText("🛡️  卡密有效期");membershipTitle.setTextColor(ink);
            membershipDetail.setText("查询账号已兑换的会员权益，到期检查无需密码。");}
            return;
        }
        long now=System.currentTimeMillis();
        boolean expired=membership.expired(now), soon=membership.soon(now);
        membershipTitle.setText(membership.title(now));
        membershipTitle.setTextColor(ink);
        membershipDetail.setText(membership.detail(now)+"\n再次进入应用或点击按钮可重新查询。");
        String key=checkedAccount+":"+membership.expiry+":"+(expired?"expired":"soon");
        if((expired||soon)&&!key.equals(alerted)&&hasWindowFocus()) {
            alerted=key;
            new AlertDialog.Builder(this).setTitle(expired?"卡密已过期":"卡密即将到期")
                .setMessage(membership.detail(now)).setPositiveButton("知道了",null).show();
        }
    }
    @Override protected void onResume(){super.onResume();if(pendingUpdateUri!=null){Uri uri=pendingUpdateUri;pendingUpdateUri=null;if(Build.VERSION.SDK_INT<26||getPackageManager().canRequestPackageInstalls())installUpdate(uri);}main.post(expiryTick);if(submitIndicator!=null)submitIndicator.resume();if(cardPanel!=null)cardPanel.resume();if(quotePanel!=null)quotePanel.resume();main.post(()->checkMembership(false));}
    @Override protected void onPause(){super.onPause();if(quotePanel!=null)quotePanel.pause();if(cardPanel!=null)cardPanel.pause();if(submitIndicator!=null)submitIndicator.pause();main.removeCallbacks(expiryTick);if(password!=null)setPasswordVisible(false);}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)renderMembership();}
    @Override public void onBackPressed(){if(busy){Toast.makeText(this,"提交中，请等待结果",Toast.LENGTH_SHORT).show();return;}super.onBackPressed();}
    @Override protected void onDestroy(){try{unregisterReceiver(downloadReceiver);}catch(Exception ignored){}super.onDestroy();if(quotePanel!=null)quotePanel.close();if(cardPanel!=null)cardPanel.close();worker.shutdown();main.removeCallbacksAndMessages(null);}
}
