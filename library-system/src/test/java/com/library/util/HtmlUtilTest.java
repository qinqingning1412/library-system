package com.library.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HtmlUtilTest {

    @Test
    void escapesHtmlSpecialChars() {
        assertEquals("&lt;script&gt;alert(1)&lt;/script&gt;", HtmlUtil.escape("<script>alert(1)</script>"));
        assertEquals("a &amp; b", HtmlUtil.escape("a & b"));
        assertEquals("&quot;quoted&quot;", HtmlUtil.escape("\"quoted\""));
        assertEquals("&#39;single&#39;", HtmlUtil.escape("'single'"));
    }

    @Test
    void nullBecomesEmpty() {
        assertEquals("", HtmlUtil.escape(null));
    }

    @Test
    void plainTextUnchanged() {
        assertEquals("Java 核心技术", HtmlUtil.escape("Java 核心技术"));
    }
}
