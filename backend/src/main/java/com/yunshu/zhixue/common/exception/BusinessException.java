package com.yunshu.zhixue.common.exception;

import com.yunshu.zhixue.common.response.FieldErrorItem;
import com.yunshu.zhixue.common.response.FileErrorItem;

import java.util.List;

/** 业务异常：由全局异常处理器映射为对应 HTTP 状态码与业务码。 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<FieldErrorItem> fieldErrors;
    private final List<FileErrorItem> fileErrors;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.message(), null, null);
    }

    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode, message, null, null);
    }

    public BusinessException(ErrorCode errorCode, String message,
                             List<FieldErrorItem> fieldErrors, List<FileErrorItem> fileErrors) {
        super(message);
        this.errorCode = errorCode;
        this.fieldErrors = fieldErrors;
        this.fileErrors = fileErrors;
    }

    public static BusinessException of(ErrorCode errorCode) {
        return new BusinessException(errorCode);
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public List<FieldErrorItem> fieldErrors() {
        return fieldErrors;
    }

    public List<FileErrorItem> fileErrors() {
        return fileErrors;
    }
}
