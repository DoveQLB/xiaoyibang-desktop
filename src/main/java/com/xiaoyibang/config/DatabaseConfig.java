package com.xiaoyibang.config;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** 本地配置：环境变量优先，其次读取工作目录下的 xiaoyibang.properties。 */
public final class DatabaseConfig {
    public final String url;
    public final String username;
    public final String password;

    public DatabaseConfig(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    public static DatabaseConfig load() {
        Properties file = new Properties();
        String path = System.getProperty("xiaoyibang.config", "xiaoyibang.properties");
        try (InputStream in = new FileInputStream(path)) {
            file.load(in);
        } catch (IOException ignored) {
            // 首次运行可以没有配置文件
        }
        String url = value("XIAOYIBANG_DB_URL", "xiaoyibang.db.url", file,
                "jdbc:mysql://127.0.0.1:3306/xiaoyibang?useUnicode=true&characterEncoding=UTF-8"
                        + "&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true");
        String user = value("XIAOYIBANG_DB_USER", "xiaoyibang.db.user", file, "campus");
        String pass = value("XIAOYIBANG_DB_PASSWORD", "xiaoyibang.db.password", file,
                "CampusLoop_Dev_2026!");
        return new DatabaseConfig(url, user, pass);
    }

    private static String value(String env, String key, Properties file, String fallback) {
        String v = System.getenv(env);
        if (v != null && !v.trim().isEmpty()) return v.trim();
        v = file.getProperty(key);
        return v == null || v.trim().isEmpty() ? fallback : v.trim();
    }
}
