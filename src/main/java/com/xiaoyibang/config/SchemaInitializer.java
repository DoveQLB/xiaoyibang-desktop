package com.xiaoyibang.config;

import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.DataAccessException;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public final class SchemaInitializer {
    private SchemaInitializer() {
    }

    public static int initialize(Database db) {
        String script;
        try (InputStream in = SchemaInitializer.class.getResourceAsStream("/sql/schema.sql")) {
            if (in == null) throw new IllegalStateException("缺少数据库脚本 /sql/schema.sql");
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new DataAccessException("读取建表脚本失败", ex);
        }
        int executed = 0;
        for (String raw : script.split(";")) {
            String sql = raw.trim();
            if (sql.isEmpty()) continue;
            db.tx(c -> {
                try (Statement statement = c.createStatement()) {
                    statement.execute(sql);
                }
            });
            executed++;
        }
        ensureColumn(db, "nickname", "VARCHAR(40) NOT NULL DEFAULT '' AFTER name");
        migrateNicknames(db);
        ensureColumn(db, "avatar", "MEDIUMBLOB NULL");
        ensureColumn(db, "avatar_mime", "VARCHAR(40) NULL");
        migrateCampusNames(db);
        return executed;
    }

    /** 旧库新增昵称后先填充匿名默认值，再为内置演示账号设置易读昵称；不覆盖用户已自定义的值。 */
    private static void migrateNicknames(Database db) {
        db.tx(c -> {
            try (Statement statement = c.createStatement()) {
                statement.executeUpdate("UPDATE `user` SET nickname=CONCAT('同学',RIGHT(student_no,4)) "
                        + "WHERE nickname IS NULL OR CHAR_LENGTH(TRIM(nickname))=0");
            }
            String[][] demos = {
                    {"admin", "dmin", "校易帮管家"},
                    {"20250001", "0001", "小易同学"},
                    {"20250002", "0002", "阿助"},
                    {"20250003", "0003", "江北小跑"},
            };
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE `user` SET nickname=? WHERE student_no=? AND nickname=?")) {
                for (String[] demo : demos) {
                    ps.setString(1, demo[2]);
                    ps.setString(2, demo[0]);
                    ps.setString(3, "同学" + demo[1]);
                    ps.executeUpdate();
                }
            }
        });
    }

    /** 校区更名：旧演示数据无损映射到哈东校区、江北校区。 */
    private static void migrateCampusNames(Database db) {
        db.tx(c -> {
            try (Statement statement = c.createStatement()) {
                statement.executeUpdate("UPDATE `user` SET campus='哈东校区' WHERE campus IN ('东湖校区','南湖校区')");
                statement.executeUpdate("UPDATE `user` SET campus='江北校区' WHERE campus='西苑校区'");
                statement.executeUpdate("UPDATE item SET campus='哈东校区' WHERE campus IN ('东湖校区','南湖校区')");
                statement.executeUpdate("UPDATE item SET campus='江北校区' WHERE campus='西苑校区'");
                statement.executeUpdate("UPDATE delegate_task SET campus='哈东校区' WHERE campus IN ('东湖校区','南湖校区')");
                statement.executeUpdate("UPDATE delegate_task SET campus='江北校区' WHERE campus='西苑校区'");
            }
        });
    }

    /** 兼容已经存在的本地库：启动时无损补充头像字段。 */
    private static void ensureColumn(Database db, String column, String definition) {
        boolean exists = db.read(c -> {
            String sql = "SELECT COUNT(*) FROM information_schema.columns "
                    + "WHERE table_schema=DATABASE() AND table_name='user' AND column_name=?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, column);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1) > 0;
                }
            }
        });
        if (!exists) {
            db.tx(c -> {
                try (Statement statement = c.createStatement()) {
                    statement.execute("ALTER TABLE `user` ADD COLUMN " + column + " " + definition);
                }
            });
        }
    }
}
