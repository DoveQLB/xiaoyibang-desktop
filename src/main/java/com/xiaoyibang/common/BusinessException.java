package com.xiaoyibang.common;

/** 可直接展示给用户的业务异常。 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
