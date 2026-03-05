package com.campus.cms;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Component
public class AuthUtil {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final String jwtSecret;

    public AuthUtil(@Value("${app.jwt-secret}") String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public String hashPassword(String password, String salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest((salt + ":" + password).getBytes(StandardCharsets.UTF_8));
            return salt + "$" + bytesToHex(hashed);
        } catch (Exception e) {
            throw new IllegalStateException("Password hashing failed", e);
        }
    }

    public boolean verifyPassword(String plainPassword, String storedHash) {
        String[] parts = storedHash.split("\\$", 2);
        if (parts.length != 2) {
            return false;
        }
        return storedHash.equals(hashPassword(plainPassword, parts[0]));
    }

    public String issueToken(long userId, String username, String role) {
        try {
            String header = b64Json(Map.of("alg", "HS256", "typ", "JWT"));
            long exp = Instant.now().plusSeconds(12 * 3600).getEpochSecond();
            String payload = b64Json(Map.of(
                    "uid", userId,
                    "username", username,
                    "role", role,
                    "exp", exp
            ));
            String signInput = header + "." + payload;
            String signature = base64Url(hmacSha256(signInput));
            return signInput + "." + signature;
        } catch (Exception e) {
            throw new IllegalStateException("Issue token failed", e);
        }
    }

    public Map<String, Object> verifyToken(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return null;
            }
            String signInput = parts[0] + "." + parts[1];
            String expectedSig = base64Url(hmacSha256(signInput));
            if (!expectedSig.equals(parts[2])) {
                return null;
            }
            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            Map<String, Object> payload = MAPPER.readValue(payloadJson, new TypeReference<>() {});
            Object exp = payload.get("exp");
            long expTime = ((Number) exp).longValue();
            if (Instant.now().getEpochSecond() > expTime) {
                return null;
            }
            return payload;
        } catch (Exception e) {
            return null;
        }
    }

    public String randomSalt(String source) {
        String base = source + ":" + Instant.now().toEpochMilli();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(base.getBytes(StandardCharsets.UTF_8));
            return bytesToHex(hash).substring(0, 16);
        } catch (Exception e) {
            throw new IllegalStateException("Generate salt failed", e);
        }
    }

    private String b64Json(Map<String, Object> map) throws Exception {
        Map<String, Object> safe = new HashMap<>(map);
        byte[] bytes = MAPPER.writeValueAsBytes(safe);
        return base64Url(bytes);
    }

    private byte[] hmacSha256(String content) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
    }

    private String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String bytesToHex(byte[] data) {
        StringBuilder sb = new StringBuilder();
        for (byte b : data) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
