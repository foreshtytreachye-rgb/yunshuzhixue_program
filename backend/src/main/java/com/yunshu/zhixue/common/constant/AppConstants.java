package com.yunshu.zhixue.common.constant;

/** 跨模块共享常量（需求 §5 阈值）。 */
public final class AppConstants {

    /** 面试默认题量（3/5/8/10/15，默认 10）。 */
    public static final int DEFAULT_INTERVIEW_QUESTION_COUNT = 10;
    /** 单问回答超时：固定 5 分钟（秒）。 */
    public static final int INTERVIEW_ANSWER_TIMEOUT_SECONDS = 300;
    /** AI 面试每日配额。 */
    public static final int DAILY_INTERVIEW_QUOTA = 5;
    /** 简答批改通过阈值（0~10 分）。 */
    public static final int SHORT_ANSWER_PASS_SCORE = 6;
    /** 分页上限（04 §2.4）。 */
    public static final int MAX_PAGE_SIZE = 100;
    /** 超级管理员角色编码（统一小写，X1）。 */
    public static final String ROLE_SUPER_ADMIN = "super_admin";
    /** 接口前缀。 */
    public static final String PORTAL_API_PREFIX = "/api/portal/v1";
    public static final String ADMIN_API_PREFIX = "/api/admin/v1";

    private AppConstants() {
    }
}
