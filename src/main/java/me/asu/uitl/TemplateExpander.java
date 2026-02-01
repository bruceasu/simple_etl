package me.asu.uitl;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TemplateExpander {

    private static final Pattern P = Pattern.compile("\\$\\{([^}]+)}");

    public static String expand(String s, Map<String, Object> ctx) {
        if (s == null) return null;
        Matcher m = P.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String key = m.group(1).trim(); // e.g. day, params.mode
            Object v = resolve(key, ctx);
            m.appendReplacement(sb, Matcher.quoteReplacement(v == null ? "" : String.valueOf(v)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static Object resolve(String key, Map<String, Object> ctx) {
        if (!key.contains(".")) return ctx.get(key);
        String[] parts = key.split("\\.");
        Object cur = ctx.get(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            if (!(cur instanceof Map<?,?> m)) return null;
            cur = m.get(parts[i]);
        }
        return cur;
    }
}