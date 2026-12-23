package com.library.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void hashIsSaltedAndVerifiable() {
        String h1 = PasswordUtil.hash("123456");
        String h2 = PasswordUtil.hash("123456");
        assertTrue(h1.startsWith("sha256$"));
        assertNotEquals(h1, h2, "相同密码两次哈希应因盐不同而不同");
        assertTrue(PasswordUtil.matches("123456", h1));
        assertTrue(PasswordUtil.matches("123456", h2));
    }

    @Test
    void wrongPasswordDoesNotMatch() {
        String h = PasswordUtil.hash("123456");
        assertFalse(PasswordUtil.matches("654321", h));
        assertFalse(PasswordUtil.matches("", h));
        assertFalse(PasswordUtil.matches(null, h));
    }

    @Test
    void legacyPlaintextStillMatchesAndNeedsRehash() {
        assertTrue(PasswordUtil.matches("123456", "123456"), "历史明文密码应仍可登录");
        assertTrue(PasswordUtil.needsRehash("123456"), "历史明文应标记为需要升级");
        assertFalse(PasswordUtil.needsRehash(PasswordUtil.hash("123456")));
    }

    @Test
    void corruptedStoredValueNeverMatches() {
        assertFalse(PasswordUtil.matches("123456", "sha256$zz$zz"));
        assertFalse(PasswordUtil.matches("123456", "sha256$onlyonepart"));
    }
}
