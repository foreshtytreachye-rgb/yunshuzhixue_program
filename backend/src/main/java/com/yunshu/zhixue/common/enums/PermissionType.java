package com.yunshu.zhixue.common.enums;

/** 权限类型（03 §5）：1 组（菜单级）/ 2 操作点（叶子）。 */
public enum PermissionType {
    GROUP(1, "组"),
    OPERATION(2, "操作点");

    private final int code;
    private final String label;

    PermissionType(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static PermissionType fromCode(int code) {
        for (PermissionType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知权限类型: " + code);
    }
}
