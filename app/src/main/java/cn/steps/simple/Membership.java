package cn.steps.simple;

import org.json.JSONObject;
import org.json.JSONArray;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.*;

/** Parses the membership expiry formats returned by the service. */
public final class Membership {
    public static final String ENDPOINT="https://zepp.net.cn/ajax.php?act=check_qq";
    public final int code;
    public final long expiry;
    public final String date;
    private Membership(int c,long e,String d){code=c;expiry=e;date=d;}
    public static String form(String account)throws Exception {
        if(account.trim().isEmpty())throw new IllegalArgumentException("请输入账号");
        return "qq="+java.net.URLEncoder.encode(account.trim(),"UTF-8")+"&site_secret="+java.net.URLEncoder.encode(StepProtocol.SITE_SECRET,"UTF-8");
    }
    public static Membership parse(JSONObject body) {
        String raw=body.optString("code","");
        int c="0".equals(raw)?0:"2".equals(raw)?2:"3".equals(raw)?3:-1;
        long time=findExpiry(body);
        String date="";
        if(time<0) {
            String source=StepProtocol.message(body)+" "+body.toString();
            Matcher matcher=Pattern.compile("(?<!\\d)(20\\d{2})[-/.年](\\d{1,2})[-/.月](\\d{1,2})日?(?:[ T]+(\\d{1,2}):(\\d{1,2})(?::(\\d{1,2}))?)?").matcher(source);
            while(matcher.find()) {
                String[] formats=matcher.group(4)==null?new String[]{"yyyy-M-d"}:new String[]{"yyyy-M-d H:mm:ss","yyyy-M-d H:mm"};
                String candidate=matcher.group(1)+"-"+matcher.group(2)+"-"+matcher.group(3)+(matcher.group(4)==null?"":" "+matcher.group(4)+":"+matcher.group(5)+(matcher.group(6)==null?"":":"+matcher.group(6)));
                for(String format:formats) {
                    SimpleDateFormat f=new SimpleDateFormat(format,Locale.CHINA);
                    f.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));f.setLenient(false);
                    ParsePosition pos=new ParsePosition(0);Date parsed=f.parse(candidate,pos);
                    if(parsed!=null&&pos.getIndex()==candidate.length()){time=parsed.getTime();date=formatShanghai(parsed.getTime(),format);break;}
                }
                if(time>=0)break;
            }
        } else date=formatShanghai(time,"yyyy-MM-dd HH:mm:ss");
        // A concrete expiry timestamp is stronger evidence than a missing or changed status code.
        if(time>=0 && c!=2)c=0;
        return new Membership(c,time,date);
    }
    private static String formatShanghai(long timestamp,String pattern) {
        SimpleDateFormat formatter=new SimpleDateFormat(pattern,Locale.CHINA);
        formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return formatter.format(new Date(timestamp));
    }
    private static long findExpiry(JSONObject object) {
        Iterator<String> keys=object.keys();
        while(keys.hasNext()) {
            String key=keys.next();Object value=object.opt(key);
            if(key.matches("(?i).*(expire|expiry|end.?time|vip.?time|到期|有效期).*")) {
                long parsed=timestamp(value);
                if(parsed>0)return parsed;
            }
            if(value instanceof JSONObject){long nested=findExpiry((JSONObject)value);if(nested>0)return nested;}
            else if(value instanceof JSONArray){JSONArray array=(JSONArray)value;for(int i=0;i<array.length();i++){Object item=array.opt(i);if(item instanceof JSONObject){long nested=findExpiry((JSONObject)item);if(nested>0)return nested;}}}
        }
        return -1;
    }
    private static long timestamp(Object value) {
        if(value==null||value==JSONObject.NULL)return -1;
        String s=String.valueOf(value).trim();
        if(!s.matches("\\d{10}|\\d{13}"))return -1;
        try{long n=Long.parseLong(s);return s.length()==10?n*1000L:n;}catch(Exception ignored){return -1;}
    }
    public boolean expired(long now){return code==3||(code==0&&expiry>=0&&now>=expiry);}
    public boolean soon(long now){return code==0&&expiry>now&&expiry-now<=3*86400000L;}
    public String title(long now){
        if(code==2)return "账号已封禁";
        if(expired(now))return "卡密已过期";
        if(soon(now))return "卡密即将到期";
        if(code==0&&expiry>=0)return "卡密有效";
        return "有效期暂无法确认";
    }
    public String detail(long now){
        if(code==2)return "网站返回账号封禁状态，请联系服务方核实。";
        if(code==3)return "网站返回会员已过期；未提供具体到期时间。请通过原网站正规续期。";
        if(code!=0||expiry<0)return "网站返回状态："+code+"。未找到可识别的到期时间，请稍后重试或到原网站核实。";
        String result="到期时间："+date+"（北京时间）";
        if(expired(now))return result+"\n当前已过期，请通过原网站正规续期。";
        long minutes=Math.max(1,(expiry-now+59999)/60000);
        long days=minutes/1440,hours=minutes%1440/60,mins=minutes%60;
        return result+"\n剩余 "+days+" 天 "+hours+" 小时 "+mins+" 分钟"+(soon(now)?"，请及时续期。":"。");
    }
}
