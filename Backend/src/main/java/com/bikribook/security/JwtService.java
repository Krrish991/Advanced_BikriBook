package com.bikribook.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final String secret;

    public JwtService(@Value("${app.jwt.secret}") String secret) {
        this.secret = secret;
    }

    public String generate(String email) {
        long exp = Instant.now().plusSeconds(86400).getEpochSecond();
        String head = enc("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String body =
                enc("{\"sub\":\"" + email.replace("\\", "").replace("\"", "") + "\",\"exp\":" + exp + "}");
        String content = head + "." + body;
        return content + "." + sign(content);
    }

    public String validateAndGetEmail(String token) {
        try {
            String[] p = token.split("\\.");
            if (p.length != 3
                    || !java.security.MessageDigest.isEqual(
                            sign(p[0] + "." + p[1]).getBytes(StandardCharsets.UTF_8),
                            p[2].getBytes(StandardCharsets.UTF_8))) return null;
            String json = new String(Base64.getUrlDecoder().decode(p[1]), StandardCharsets.UTF_8);
            java.util.regex.Matcher m =
                    java.util.regex.Pattern.compile("\\\"sub\\\":\\\"([^\\\"]+)\\\".*?\\\"exp\\\":(\\d+)")
                            .matcher(json);
            if (!m.find() || Long.parseLong(m.group(2)) < Instant.now().getEpochSecond()) return null;
            return m.group(1);
        } catch (Exception e) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String enc(String s) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
}
