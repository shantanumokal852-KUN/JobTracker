package com.jobtracker.validation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SafeHttpUrlValidatorUnitTest {

    private final SafeHttpUrlValidator validator = new SafeHttpUrlValidator();

    @Test
    void shouldAllowNullBlankAndValidHttpOrHttpsUrls() {
        assertThat(validator.isValid(null, null)).isTrue();
        assertThat(validator.isValid("", null)).isTrue();
        assertThat(validator.isValid("   ", null)).isTrue();
        assertThat(validator.isValid("http://example.com/jobs/1", null)).isTrue();
        assertThat(validator.isValid("https://careers.acme.com/apply?role=dev#top", null)).isTrue();
        assertThat(validator.isValid("HTTPS://MEET.GOOGLE.COM/abc-defg-hij", null)).isTrue();
        assertThat(validator.isValid("  https://example.com:8443/path  ", null)).isTrue();
    }

    @Test
    void shouldRejectDangerousSchemesAndMalformedUrls() {
        assertThat(validator.isValid("javascript:alert(1)", null)).isFalse();
        assertThat(validator.isValid("JAVASCRIPT:alert(document.cookie)", null)).isFalse();
        assertThat(validator.isValid("data:text/html,<script>alert(1)</script>", null)).isFalse();
        assertThat(validator.isValid("file:///etc/passwd", null)).isFalse();
        assertThat(validator.isValid("ftp://files.example.com/job.pdf", null)).isFalse();
        assertThat(validator.isValid("vbscript:msgbox(1)", null)).isFalse();
        assertThat(validator.isValid("not-a-url", null)).isFalse();
        assertThat(validator.isValid("https://", null)).isFalse();
        assertThat(validator.isValid("http:///missing-host", null)).isFalse();
        assertThat(validator.isValid("https://bad host.example.com", null)).isFalse();
        assertThat(validator.isValid("http://example.com:99999", null)).isFalse();
    }
}
