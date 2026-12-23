package com.library.util;

/**
 * HTML 输出转义工具。
 * 凡是把数据库里的内容（书名、作者、用户名等）拼进 HTML 的地方，
 * 都必须先经过 escape()，否则存储型 XSS 可以通过书名注入脚本。
 */
public final class HtmlUtil {

    private HtmlUtil() {
    }

    public static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '<':
                    sb.append("&lt;");
                    break;
                case '>':
                    sb.append("&gt;");
                    break;
                case '&':
                    sb.append("&amp;");
                    break;
                case '"':
                    sb.append("&quot;");
                    break;
                case '\'':
                    sb.append("&#39;");
                    break;
                default:
                    sb.append(c);
            }
        }
        return sb.toString();
    }
}
