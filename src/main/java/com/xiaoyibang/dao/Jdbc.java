package com.xiaoyibang.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

final class Jdbc {
    private Jdbc() {
    }

    static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }

    static void setTime(PreparedStatement ps, int index, LocalDateTime value) throws SQLException {
        ps.setTimestamp(index, value == null ? null : Timestamp.valueOf(value));
    }
}
