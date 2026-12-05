package cn.steps.simple;

import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import org.json.JSONObject;

public final class StepProtocol {
    public static final String ENDPOINT = "https://zepp.net.cn/ajax.php?act=yd";
    // Fixed public-site form token; it is not a per-request signature.
    static final String SITE_SECRET = "Zkd_82sdfKpNqW2309xqwe";
    public static int validate(String account, String password, String steps) {
        if (account.trim().isEmpty()) throw new IllegalArgumentException("请输入 Zepp 账号");
        if (password.isEmpty()) throw new IllegalArgumentException("请输入 Zepp 密码");
        int n;
        try { n = Integer.parseInt(steps.trim()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("步数必须为 0–98800 的整数"); }
        if (n < 0 || n > 98800) throw new IllegalArgumentException("步数必须为 0–98800 的整数");
        return n;
    }
    private static String encode(String value) throws UnsupportedEncodingException {
        return URLEncoder.encode(value, "UTF-8");
    }
    public static String form(String account, String password, int steps) throws UnsupportedEncodingException {
        validate(account, password, Integer.toString(steps));
        // apiSelect is commented out in the current site; jQuery omits undefined api.
        // Match the actual form submitted by the site's step form.
        return "account=" + encode(account.trim()) + "&password=" + encode(password)
            + "&steps=" + steps + "&motic=0&force=1&site_secret=" + encode(SITE_SECRET);
    }
    static String claimCardForm() throws UnsupportedEncodingException {
        return "act=km_get&site_secret=" + encode(SITE_SECRET);
    }
    static String checkCardForm(String card) throws UnsupportedEncodingException {
        String normalized = Redemption.normalize(card == null ? "" : card);
        if (normalized.isEmpty()) throw new IllegalArgumentException("请输入有效卡密");
        return "act=check_km&km=" + encode(normalized) + "&site_secret=" + encode(SITE_SECRET);
    }
    public static boolean accepted(JSONObject body) {
        // Only an explicit success response confirms that the step request was accepted.
        // 203 / not_bind_wechat is a gate, not a successful submission.
        return "200".equals(body.optString("code", ""));
    }
    public static String message(JSONObject body) {
        String s = body.optString("msg", "");
        if (s.trim().isEmpty()) return "服务未返回说明，请稍后检查微信运动";
        // Render as plain text only, never execute server markup.
        return s.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("<[^>]*>", "");
    }
}
