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
    private final int blue = Color.rgb(100,108,116), ink = Color.rgb(55,60,66), muted = Color.rgb(126,133,140), surface = Color.rgb(245,246,247);
    private EditText account, password, steps;
    private TextView stepsValue, updateStatus;
    private ValueAnimator stepValueAnimator;
    private int displayedSteps = 15570;
    private SeekBar stepSlider;
    private Button updateButton;
    private int minimumSteps = 1, lastSuccessfulSteps = 0, lastSubmittedSteps = 0;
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
        e.setBackground(bg(Color.rgb(241,243,244),12)); e.setMinHeight(dp(54));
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
        LinearLayout root = column(); root.setPadding(dp(24),dp(24),dp(24),dp(20)); root.setBackgroundColor(surface); scroll.addView(root);
        scroll.setOnApplyWindowInsetsListener((v,insets)-> {
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        setContentView(scroll);
        TextView appTitle=text("步数助手",14,blue,true); appTitle.setGravity(Gravity.CENTER);
        add(root,appTitle,0);
        TextView heroTitle=text("轻松同步每一步",28,ink,false); heroTitle.setGravity(Gravity.CENTER);
        add(root,heroTitle,16);
        TextView heroSubtitle=text("设置目标步数，点击即可提交",14,muted,false); heroSubtitle.setGravity(Gravity.CENTER);
        add(root,heroSubtitle,6);
        LinearLayout card = column(); card.setBackground(bg(Color.WHITE,20)); card.setPadding(dp(18),dp(14),dp(18),dp(18)); add(root,card,12);
        label(card,"Zepp 账号"); account = input("邮箱 / 手机号",InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS); add(card,account,8);
        label(card,"密码");
        FrameLayout passrow = new FrameLayout(this);
        passrow.setBackground(bg(Color.rgb(241,243,244),12));
        password = input("请输入密码",InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setBackgroundColor(Color.TRANSPARENT);
        password.setPadding(dp(16),dp(12),dp(60),dp(12));
        password.setTransformationMethod(PasswordTransformationMethod.getInstance());
        passrow.addView(password,new FrameLayout.LayoutParams(-1,-2));
        eye=new ImageButton(this);eye.setImageDrawable(new EyeDrawable(false));
        eye.setContentDescription("显示密码");eye.setPadding(dp(12),dp(12),dp(12),dp(12));
        eye.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Color.rgb(218,225,235)),null,bg(Color.WHITE,24)));
        FrameLayout.LayoutParams ep=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.END|Gravity.CENTER_VERTICAL);
        ep.rightMargin=dp(4);passrow.addView(eye,ep);
        eye.setOnClickListener(v->setPasswordVisible(!passwordVisible)); add(card,passrow,8);
        label(card,"目标步数");
        steps = input("1–98800",InputType.TYPE_CLASS_NUMBER); steps.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)}); steps.setVisibility(View.GONE);
        stepsValue = text("15,570 步",28,blue,true); stepsValue.setGravity(Gravity.CENTER); add(card,stepsValue,2);
        stepSlider = new SeekBar(this); stepSlider.setMax(98800); stepSlider.setProgressTintList(android.content.res.ColorStateList.valueOf(blue)); stepSlider.setThumbTintList(android.content.res.ColorStateList.valueOf(blue)); stepSlider.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(229,231,235))); stepSlider.setMinHeight(dp(52)); stepSlider.setPadding(dp(12),dp(12),dp(12),dp(12)); stepSlider.setScaleY(1.0f); stepSlider.setThumbOffset(dp(12)); stepSlider.setSplitTrack(false); GradientDrawable roundThumb=new GradientDrawable(); roundThumb.setShape(GradientDrawable.OVAL); roundThumb.setColor(blue); roundThumb.setSize(dp(24),dp(24)); stepSlider.setThumb(roundThumb); android.graphics.drawable.GradientDrawable trackBg=bg(Color.rgb(229,231,235),8); android.graphics.drawable.GradientDrawable trackFg=bg(blue,8); android.graphics.drawable.ClipDrawable clipped=new android.graphics.drawable.ClipDrawable(trackFg,Gravity.LEFT,android.graphics.drawable.ClipDrawable.HORIZONTAL); android.graphics.drawable.LayerDrawable track=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{trackBg,clipped}); track.setId(0,android.R.id.background); track.setId(1,android.R.id.progress); stepSlider.setProgressDrawable(track); add(card,stepSlider,2);
        TextView rangeHint=text("最低步数跟随上次提交记录，不可调低",12,muted,false); add(card,rangeHint,0);
        stepSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int progress,boolean fromUser){int value=Math.max(minimumSteps,Math.min(98800,minimumSteps+progress));steps.setText(Integer.toString(value));if(fromUser)animateStepValue(value);else{displayedSteps=value;stepsValue.setText(String.format(Locale.CHINA,"%,d 步",value));}rangeHint.setText("最低 " + String.format(Locale.CHINA,"%,d",minimumSteps) + " 步 · 最高 98,800 步");}
            public void onStartTrackingTouch(SeekBar bar){bar.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);}
            public void onStopTrackingTouch(SeekBar bar){bar.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);}
        });
        remember = new CheckBox(this); remember.setText("加密记住账号和密码");remember.setTextSize(13);remember.setTextColor(muted);add(card,remember,14);
        remember.setOnCheckedChangeListener((v,checked)->{if(!checked)vault.clear();});
        submit = new Button(this);submit.setText("立即提交");submit.setTextSize(16);submit.setTextColor(Color.WHITE);submit.setAllCaps(false);submit.setBackground(bg(blue,28));submit.setMinHeight(dp(56));add(card,submit,12);submit.setOnClickListener(v->startSubmit());
        cardPanel=new CardPanel(this,key->showRedemption(key));add(card,cardPanel,14);
        TextView note=text("由 zepp.net.cn 提供提交服务，账号密码将发送至该网站。",11,muted,false);note.setLineSpacing(dp(3),1);add(card,note,14);
        LinearLayout membershipCard = column();
        membershipCard.setBackground(bg(Color.WHITE,20));
        membershipCard.setPadding(dp(18),dp(16),dp(18),dp(12));
        add(root,membershipCard,24);
        membershipTitle=text("卡密有效期",15,ink,true);
        membershipDetail=text("查询账号已兑换的会员权益，到期检查无需密码。",13,muted,false);
        membershipDetail.setLineSpacing(dp(3),1);
        add(membershipCard,membershipTitle,0); add(membershipCard,membershipDetail,6);
        checkExpiry=new Button(this); checkExpiry.setText("重新检查"); checkExpiry.setTextColor(blue);
        checkExpiry.setTextSize(12); checkExpiry.setAllCaps(false);
        checkExpiry.setBackground(bg(Color.rgb(235,237,239),18));checkExpiry.setMinHeight(0);checkExpiry.setMinimumHeight(0);checkExpiry.setPadding(dp(10),0,dp(10),0);
        LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER);
        FrameLayout checkTouch=new FrameLayout(this);
        checkTouch.addView(checkExpiry,new FrameLayout.LayoutParams(dp(104),dp(36),Gravity.CENTER));
        checkTouch.setOnClickListener(v->checkMembership(true));
        actions.addView(checkTouch,new LinearLayout.LayoutParams(dp(120),dp(48)));
        checkExpiry.setOnClickListener(v->checkMembership(true));
        add(membershipCard,actions,12);
        account.setOnFocusChangeListener((v,hasFocus)->{if(!hasFocus)checkMembership(false);});
        account.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int c,int f){}
            public void onTextChanged(CharSequence s,int a,int b,int c){
                membership=null; checkedAccount=""; lastCheck=0; renderMembership();
            }
            public void afterTextChanged(Editable e){}
        });
        LinearLayout status = column();status.setPadding(0,0,0,0);add(root,status,18);
        resultTitle=text("等待提交",14,ink,true);result=text("首次填写账号密码后，点击“立即提交”。",13,muted,false);result.setLineSpacing(dp(4),1);LinearLayout statusHeader=new LinearLayout(this);statusHeader.setGravity(Gravity.CENTER_VERTICAL);
        submitIndicator=new SubmitIndicator(this);submitIndicator.setVisibility(View.GONE);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(28),dp(28));ip.rightMargin=dp(10);
        statusHeader.addView(submitIndicator,ip);statusHeader.addView(resultTitle,new LinearLayout.LayoutParams(0,-2,1));
        add(status,statusHeader,0);add(status,result,6);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(root,text("需提前在 Zepp 中绑定微信运动。目标步数小于当前步数时，可能不会同步。",12,muted,false),18);
        clear=new Button(this);clear.setText("清除保存的账号");clear.setTextSize(13);clear.setAllCaps(false);clear.setTextColor(ink);clear.setMinHeight(dp(0));clear.setMinimumHeight(dp(0));clear.setPadding(dp(18),0,dp(18),0);clear.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Color.rgb(218,222,226)),bg(Color.rgb(239,241,243),22),bg(Color.WHITE,22)));LinearLayout clearWrap=new LinearLayout(this);clearWrap.setGravity(Gravity.CENTER);FrameLayout clearFrame=new FrameLayout(this);clearFrame.addView(clear,new FrameLayout.LayoutParams(dp(184),dp(44),Gravity.CENTER));clearWrap.addView(clearFrame,new LinearLayout.LayoutParams(-1,dp(52)));add(root,clearWrap,8);
        clear.setOnClickListener(v->{submitIndicator.pause();submitIndicator.setVisibility(View.GONE);vault.clear();remember.setChecked(false);account.setText("");password.setText("");resultTitle.setText("已清除");result.setText("本机保存的账号密码已删除。");});
        quotePanel=new QuotePanel(this);add(root,quotePanel,20);
        View space = new View(this); root.addView(space,new LinearLayout.LayoutParams(1,0,1));
        LinearLayout updateCard=column(); updateCard.setGravity(Gravity.CENTER_HORIZONTAL); updateCard.setPadding(dp(12),dp(8),dp(12),dp(8)); add(root,updateCard,18);
        updateStatus=text("",11,muted,false); updateStatus.setGravity(Gravity.CENTER); updateStatus.setVisibility(View.GONE);
        updateButton=new Button(this); updateButton.setAllCaps(false); updateButton.setTextColor(ink); updateButton.setGravity(Gravity.CENTER); updateButton.setMinHeight(dp(0)); updateButton.setMinimumHeight(dp(0)); updateButton.setPadding(dp(14),dp(4),dp(14),dp(4)); updateButton.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Color.rgb(220,222,224)),bg(Color.rgb(239,240,241),16),bg(Color.WHITE,16))); LinearLayout.LayoutParams updateParams=new LinearLayout.LayoutParams(dp(148),dp(48)); updateParams.gravity=Gravity.CENTER_HORIZONTAL; updateCard.addView(updateButton,updateParams); setUpdateButtonLabel("检查更新"); updateCard.addView(updateStatus,new LinearLayout.LayoutParams(-1,dp(22))); updateButton.setOnClickListener(v->checkForUpdates());
        TextView developer=text("开发者 · @π",12,muted,false); developer.setGravity(Gravity.CENTER); add(root,developer,16);
        android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);
        lastSuccessfulSteps=prefs.getInt("last_successful_steps",0);
        int savedSteps=prefs.getInt("steps",15570);
        int migratedSubmitted=prefs.getInt("last_submitted_steps",
            prefs.contains("last_successful_steps")?lastSuccessfulSteps:(prefs.contains("steps")?savedSteps:0));
        lastSubmittedSteps=Math.max(lastSuccessfulSteps,migratedSubmitted);
        configureStepSlider(Math.max(lastSubmittedSteps,savedSteps));
        try { JSONObject saved=vault.load();if(saved!=null){account.setText(saved.optString("account"));password.setText(saved.optString("password"));remember.setChecked(true);} }
        catch(Exception e){vault.clear();result.setText("保存的信息无法解密，请重新输入。");}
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
        minimumSteps=Math.max(1,Math.min(98800,Math.max(lastSuccessfulSteps,lastSubmittedSteps)));
        int value=Math.max(minimumSteps,Math.min(98800,selected));
        steps.setText(Integer.toString(value));
        displayedSteps=value; stepsValue.setText(String.format(Locale.CHINA,"%,d 步",value));
        stepSlider.setMax(98800-minimumSteps);
        stepSlider.setProgress(Math.max(0,Math.min(stepSlider.getMax(),value-minimumSteps)));
        stepsValue.setText(String.format(Locale.CHINA,"%,d 步",value));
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
        String label = title + "\n当前版本 v" + getVersionName();
        android.text.SpannableString styled = new android.text.SpannableString(label);
        int versionStart = title.length() + 1;
        styled.setSpan(new android.text.style.RelativeSizeSpan(0.88f), versionStart, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new android.text.style.ForegroundColorSpan(muted), versionStart, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        updateButton.setText(styled);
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
        lastSubmittedSteps=Math.max(lastSubmittedSteps,n);
        getPreferences(MODE_PRIVATE).edit().putInt("steps",n).putInt("last_submitted_steps",lastSubmittedSteps).apply();
        configureStepSlider(n);
        InputMethodManager keyboard=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);keyboard.hideSoftInputFromWindow(steps.getWindowToken(),0);
        setBusy(true);submitIndicator.resume();submitIndicator.showState(SubmitIndicator.LOADING);resultTitle.setText("正在连接服务");result.setText("正在提交 "+n+" 步，请勿重复操作。");
        worker.execute(()->{
            String title, detail; int feedback=SubmitIndicator.UNKNOWN;
            try {JSONObject body=ApiClient.submit(user,pass,n); boolean ok=StepProtocol.accepted(body);
                feedback=ok?SubmitIndicator.ACCEPTED:SubmitIndicator.ERROR;
                title=ok?"服务已接受请求":"提交未成功";
                detail=redact(StepProtocol.message(body),user,pass)+"\n返回码："+body.optString("code","未知");
                if(ok)detail+="\n请打开微信运动确认实际同步结果。";
            }catch(SocketTimeoutException e){title="请求超时";detail="提交结果暂不确定，请先检查微信运动，再决定是否重试。";}
            catch(javax.net.ssl.SSLException e){title="安全连接失败";detail="请检查网络、系统时间和服务证书后重试。";}
            catch(Exception e){title="连接或响应异常";detail=redact(e.getMessage()==null?"请检查网络后重试。":e.getMessage(),user,pass)+"\n请先确认微信运动是否已更新。";}
            final String t=title,d=detail; final int outcome=feedback; final boolean accepted=feedback==SubmitIndicator.ACCEPTED; main.post(()->{if(isFinishing()||isDestroyed())return;setBusy(false);submitIndicator.showState(outcome);if(accepted){lastSuccessfulSteps=n;getPreferences(MODE_PRIVATE).edit().putInt("last_successful_steps",n).apply();configureStepSlider(n);}checkMembership(true);resultTitle.setText(t);result.setText(d+"\n"+new SimpleDateFormat("HH:mm:ss",Locale.CHINA).format(new Date()));});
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
            if(checkedAccount.isEmpty()){membershipTitle.setText("卡密有效期");membershipTitle.setTextColor(ink);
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
