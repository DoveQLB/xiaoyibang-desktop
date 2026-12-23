package com.xiaoyibang.dao;

import com.xiaoyibang.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** JDBC 连接与事务边界。Service 层决定事务，DAO 层只使用传入的连接。 */
public final class Database {
    @FunctionalInterface
    public interface SqlFunction<T> {
        T apply(Connection connection) throws Exception;
    }

    @FunctionalInterface
    public interface SqlConsumer {
        void accept(Connection connection) throws Exception;
    }

    private final DatabaseConfig config;

    public Database(DatabaseConfig config) {
        this.config = config;
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ex) {
            throw new DataAccessException("未找到 MySQL JDBC 驱动", ex);
        }
    }

    public Connection open() throws SQLException {
        return DriverManager.getConnection(config.url, config.username, config.password);
    }

    public <T> T tx(SqlFunction<T> action) {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                T result = action.apply(connection);
                connection.commit();
                return result;
            } catch (RuntimeException ex) {
                rollbackQuietly(connection);
                throw ex;
            } catch (Exception ex) {
                rollbackQuietly(connection);
                throw new DataAccessException("数据库事务失败：" + rootMessage(ex), ex);
            }
        } catch (SQLException ex) {
            throw new DataAccessException("无法连接本地 MySQL：" + rootMessage(ex), ex);
        }
    }

    public void tx(SqlConsumer action) {
        tx(connection -> {
            action.accept(connection);
            return null;
        });
    }

    public <T> T read(SqlFunction<T> action) {
        try (Connection connection = open()) {
            return action.apply(connection);
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DataAccessException("读取本地数据库失败：" + rootMessage(ex), ex);
        }
    }

    public void ping() {
        read(connection -> {
            try (java.sql.Statement statement = connection.createStatement()) {
                statement.execute("SELECT 1");
            }
            return null;
        });
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
        }
    }

    public static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) current = current.getCause();
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }
}
