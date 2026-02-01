package me.asu.simple_etl;

import org.springframework.stereotype.Component;

@Component
public class EnvSecretProvider implements SecretProvider {

    @Override
    public DbSecret get(String name) {
        return switch (name) {
            case "meta" -> new DbSecret(
                    required("DB_META_URL"),
                    required("DB_META_USER"),
                    decryptIfNeeded(required("DB_META_PASS"))
            );
            case "biz" -> new DbSecret(
                    required("DB_BIZ_URL"),
                    required("DB_BIZ_USER"),
                    decryptIfNeeded(required("DB_BIZ_PASS"))
            );
            default -> throw new IllegalArgumentException("Unknown secret name: " + name);
        };
    }

    private static String required(String k) {
        String v = System.getenv(k);
        if (v == null || v.isBlank()) throw new IllegalStateException("Missing env var: " + k);
        return v;
    }

    // 可替换为你自己的解密逻辑：KMS 解密后的明文也可直接传入
    private static String decryptIfNeeded(String v) {
        // 示例：ENC(base64:xxxx) -> 你自定义解密
        if (v.startsWith("ENC(") && v.endsWith(")")) {
            String payload = v.substring(4, v.length() - 1);
            // TODO: implement your decrypt(payload)
            // 为了示例可运行，这里先原样返回 payload
            return payload;
        }
        return v;
    }
}