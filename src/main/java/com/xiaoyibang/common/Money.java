package com.xiaoyibang.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    private Money() {
    }

    public static BigDecimal normalize(BigDecimal value, String field, boolean allowZero) {
        if (value == null) throw new BusinessException(field + "不能为空");
        if (!allowZero && value.signum() <= 0) throw new BusinessException(field + "必须大于 0");
        if (allowZero && value.signum() < 0) throw new BusinessException(field + "不能为负数");
        if (value.stripTrailingZeros().scale() > 2) throw new BusinessException(field + "最多保留两位小数");
        BigDecimal normalized = value.setScale(2, RoundingMode.UNNECESSARY);
        if (normalized.compareTo(new BigDecimal("100000.00")) > 0) {
            throw new BusinessException(field + "金额超出系统上限");
        }
        return normalized;
    }
}
