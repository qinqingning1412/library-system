package com.library.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * 密码哈希工具（SHA-256 + 随机盐）。
 *
 * 存储格式：sha256$&lt;salt-hex&gt;$&lt;hash-hex&gt;，例如 sha256$1a2b...$9f8e...
 *
 * 兼容历史数据：库里如果是明文（旧数据），matches() 仍按明文比对，
 * 登录成功后由 LoginServlet 调用 needsRehash() 判断并就地升级为哈希存储，
 * 这样不需要手工重置已有账号的密码。
 */
public final class PasswordUtil {

    private static final String PREFIX = "sha256$";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /** 生成带随机盐的哈希串，用于存储。 */
    public static String hash(String rawPassword) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return PREFIX + HexFormat.of().formatHex(salt) + "$" + HexFormat.of().formatHex(digest(salt, rawPassword));
    }

    /** 校验明文密码是否与存储值匹配；同时兼容历史明文存储。 */
    public static boolean matches(String rawPassword, String stored) {
        if (rawPassword == null || stored == null || stored.isEmpty()) {
            return false;
        }
        if (stored.startsWith(PREFIX)) {
            String[] parts = stored.split("\\$");
            if (parts.length != 3) {
                return false;
            }
            try {
                byte[] salt = HexFormat.of().parseHex(parts[1]);
                byte[] expected = HexFormat.of().parseHex(parts[2]);
                return MessageDigest.isEqual(digest(salt, rawPassword), expected);
            } catch (IllegalArgumentException e) {
                return false;
            }
        }
        // 历史明文密码，按原样比对
        return stored.equals(rawPassword);
    }

    /** 存储值是否还是历史明文、需要在下次登录时升级为哈希。 */
    public static boolean needsRehash(String stored) {
        return stored != null && !stored.isEmpty() && !stored.startsWith(PREFIX);
    }

    private static byte[] digest(byte[] salt, String rawPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            return md.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK 缺少 SHA-256 算法", e);
        }
    }
}
