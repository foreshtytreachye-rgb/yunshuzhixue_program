package com.yunshu.zhixue.common.response;

import java.util.List;

/**
 * 统一响应结构（04 §2.3）。
 *
 * <p>成功：HTTP 2xx + code=0；失败：真实 HTTP 状态码 + 5 位业务码。
 * 业务码表见 docs/design/04.API接口设计.md 附录 B。</p>
 */
public record ApiResponse<T>(
        int code,
        String message,
        T data,
        List<FieldErrorItem> fieldErrors,
        List<FileErrorItem> fileErrors
) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data, null, null);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(0, "ok", null, null, null);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null, null, null);
    }

    public static <T> ApiResponse<T> error(int code, String message, List<FieldErrorItem> fieldErrors) {
        return new ApiResponse<>(code, message, null, fieldErrors, null);
    }

    public static <T> ApiResponse<T> fileError(int code, String message, List<FileErrorItem> fileErrors) {
        return new ApiResponse<>(code, message, null, null, fileErrors);
    }
}
