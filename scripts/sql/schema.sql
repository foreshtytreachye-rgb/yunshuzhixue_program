-- ============================================================================
-- 云枢智学 · 数据库建表脚本（唯一来源）
-- ----------------------------------------------------------------------------
-- 依据：docs/design/03.数据库设计.md（v1.0 + 阶段 5 评审 A1/A2/A9 + 阶段 11 D4-17 结论）
--        docs/design/05.设计方案评审结果.md（A1~A10 闭环）
--        docs/design/04.API接口设计.md（D4-8 / D4-9 / D4-13 / D4-17 / D4-21）
-- 规范：docs/rules/database-rules.md
-- 说明：
--   1. 全库 23 张业务表，字符集 utf8mb4 / 排序规则 utf8mb4_0900_ai_ci（MySQL 8）
--   2. 统一自增主键 id；全部 snake_case；**不使用物理外键**，表间以 *_id 逻辑关联，
--      关联校验与删除保护由应用层 service 事务完成
--   3. 时间统一 DATETIME + UTC 存储，展示层转 Asia/Shanghai
--   4. 全站业务表逻辑删除 delete_flag；例外：operation_log（物理清空）、
--      role_permission（全量覆盖）、system_setting（无删除接口）
--   5. 权限组节点 id 1~9（system 组节点 id=8，与 05 评审 Z1 一致），
--      叶子权限 id 沿用 04 附录 A；interviewbank:upload（id 22）已删除且不复用
--   6. 内置管理员密码哈希为**非法 BCrypt 占位值**，由应用启动时
--      BuiltinAdminInitializer 按 APP_DEFAULT_PASSWORD 重新生成（03 §9-5）
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `yszx`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE `yszx`;

SET NAMES utf8mb4;
SET time_zone = '+00:00';

-- ============================================================================
-- 1. 学员端账号
-- ============================================================================

CREATE TABLE `student` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `mobile` VARCHAR(11) NOT NULL COMMENT '手机号（11 位），登录账号',
  `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希',
  `nickname` VARCHAR(50) NOT NULL COMMENT '用户名（个人中心可编辑，注册时应用层赋默认值）',
  `avatar` VARCHAR(500) NULL COMMENT '头像 URL（MinIO）',
  `email` VARCHAR(100) NULL COMMENT '邮箱（全局唯一，允许多行 NULL）',
  `gender` TINYINT NOT NULL DEFAULT 0 COMMENT '性别：0 保密 / 1 男 / 2 女',
  `preferred_subject_id` BIGINT UNSIGNED NULL COMMENT '偏好学科 → subject.id',
  `guide_finished` TINYINT NOT NULL DEFAULT 0 COMMENT '新手引导是否看过：1 是 / 0 否',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 已启用 / 0 已禁用',
  `last_login_at` DATETIME NULL COMMENT '最后登录时间（UTC）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_mobile` (`mobile`),
  UNIQUE KEY `uk_student_email` (`email`),
  KEY `idx_student_created_at` (`created_at`),
  KEY `idx_student_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员表';

-- ============================================================================
-- 2. 内容管理
-- ============================================================================

CREATE TABLE `subject` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(50) NOT NULL COMMENT '学科名称',
  `icon` VARCHAR(50) NOT NULL COMMENT '图标（Emoji）',
  `description` VARCHAR(255) NOT NULL COMMENT '描述',
  `theme_color` VARCHAR(20) NOT NULL DEFAULT '#000000' COMMENT '主题色（预置色板）',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序（越小越靠前）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_subject_name` (`name`),
  KEY `idx_subject_sort` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学科表';

CREATE TABLE `stage` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '学科 → subject.id',
  `name` VARCHAR(50) NOT NULL COMMENT '阶段名称',
  `icon` VARCHAR(50) NULL COMMENT '图标（留空默认）',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 启用 / 0 禁用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stage_subject_name` (`subject_id`, `name`),
  KEY `idx_stage_subject` (`subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='阶段表';

CREATE TABLE `course` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(100) NOT NULL COMMENT '课程名称',
  `cover_url` VARCHAR(500) NULL COMMENT '封面 URL（外链）',
  `duration_minutes` INT NOT NULL DEFAULT 0 COMMENT '时长（分钟）',
  `source` TINYINT NOT NULL DEFAULT 1 COMMENT '课程来源：1 B站 / 2 其他',
  `link` VARCHAR(500) NULL COMMENT '课程链接',
  `bvid` VARCHAR(20) NULL COMMENT 'BV 号（唯一，非 B 站来源为空）',
  `subject_id` BIGINT UNSIGNED NULL COMMENT '主学科 → subject.id；NULL=其他学科',
  `sort_order` INT NULL COMMENT '展示排序号（批量导入按行序写入；NULL=非导入批次）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_bvid` (`bvid`),
  KEY `idx_course_subject` (`subject_id`),
  KEY `idx_course_source` (`source`),
  KEY `idx_course_sort` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='B 站课程库';

CREATE TABLE `course_subject` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `course_id` BIGINT UNSIGNED NOT NULL COMMENT '课程 → course.id',
  `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '学科 → subject.id',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_subject` (`course_id`, `subject_id`),
  KEY `idx_course_subject_subject` (`subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='课程-学科多学科关联表';

CREATE TABLE `question` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stage_id` BIGINT UNSIGNED NOT NULL COMMENT '阶段 → stage.id',
  `type` TINYINT NOT NULL COMMENT '题目类型：1 单选 / 2 多选 / 3 判断 / 4 简答',
  `difficulty` TINYINT NOT NULL DEFAULT 2 COMMENT '难度：1 简单 / 2 中等 / 3 困难',
  `content` TEXT NOT NULL COMMENT '题干',
  `answer` TEXT NULL COMMENT '判断题「正确/错误」文本；简答参考答案（保留换行，可空）；单选/多选为空（正确项在选项表）',
  `analysis` TEXT NULL COMMENT '解析',
  `tags` VARCHAR(255) NULL COMMENT '标签（半角逗号分隔）',
  `status` TINYINT NOT NULL DEFAULT 3 COMMENT '状态：1 已上架 / 2 已下架 / 3 待审核 / 4 草稿（预留，不启用）/ 5 已驳回',
  `reject_reason` VARCHAR(255) NULL COMMENT '驳回原因（审核不通过写入，通过/重新提交时清空）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_question_stage` (`stage_id`),
  KEY `idx_question_status` (`status`),
  KEY `idx_question_type_difficulty` (`type`, `difficulty`),
  KEY `idx_question_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题库题目表';

CREATE TABLE `question_option` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `question_id` BIGINT UNSIGNED NOT NULL COMMENT '题目 → question.id',
  `option_key` VARCHAR(4) NOT NULL COMMENT '选项标识 A~F（最多 6 项，从 A 起连续无空洞）',
  `option_text` VARCHAR(500) NOT NULL COMMENT '选项内容',
  `is_correct` TINYINT NOT NULL DEFAULT 0 COMMENT '是否正确项：1 是 / 0 否',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '选项排序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_question_option` (`question_id`, `option_key`),
  KEY `idx_question_option_qid` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='题目选项表';

CREATE TABLE `interview_question` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '学科 → subject.id',
  `content` TEXT NOT NULL COMMENT '题干',
  `reference_answer` TEXT NULL COMMENT '参考答案（可留空）',
  `topic` VARCHAR(50) NULL COMMENT '主题（NULL=未分类；自由文本，不与词表比对）',
  `difficulty` TINYINT NOT NULL DEFAULT 2 COMMENT '难度：1 简单 / 2 中等 / 3 困难',
  `tags` VARCHAR(255) NULL COMMENT '标签（半角逗号分隔）',
  `source_type` TINYINT NOT NULL DEFAULT 2 COMMENT '来源：1 知识库文档解析（历史值，不再产生）/ 2 手工录入 / 3 手动导入（Excel）',
  `source_doc_name` VARCHAR(255) NULL COMMENT '来源文档名（Excel 场景为上传文件名，文件不入库）',
  `source_seq` INT NULL COMMENT '文档内数据行序号（表头不计，从 1 开始）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 已上架 / 2 已下架',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_interview_question_subject_status` (`subject_id`, `status`),
  KEY `idx_interview_question_topic` (`topic`),
  KEY `idx_interview_question_difficulty` (`difficulty`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试题库表';

CREATE TABLE `interview_topic` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `subject_id` BIGINT UNSIGNED NULL COMMENT '学科 → subject.id；NULL=全局主题',
  `name` VARCHAR(50) NOT NULL COMMENT '主题名称（同学科内唯一；全局主题名由应用层校验）',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_topic_subject_name` (`subject_id`, `name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试题主题词表（初始为空，主题维护本轮暂缓 D4-21）';

CREATE TABLE `learning_route` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(100) NOT NULL COMMENT '路线名称',
  `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '关联学科 → subject.id（单学科）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 启用 / 0 禁用',
  `icon` VARCHAR(50) NULL COMMENT '路线图标',
  `target_education` VARCHAR(100) NULL COMMENT '适合学历',
  `description` TEXT NULL COMMENT '路线描述',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_learning_route_subject` (`subject_id`),
  KEY `idx_learning_route_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学习路线表';

CREATE TABLE `route_course` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `route_id` BIGINT UNSIGNED NOT NULL COMMENT '路线 → learning_route.id',
  `course_id` BIGINT UNSIGNED NOT NULL COMMENT '课程 → course.id（含跨学科补充课程）',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '课程顺序（即学习顺序）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_route_course` (`route_id`, `course_id`),
  KEY `idx_route_course_course` (`course_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='路线-课程关联表';

CREATE TABLE `route_course_completion` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` BIGINT UNSIGNED NOT NULL COMMENT '学员 → student.id',
  `route_course_id` BIGINT UNSIGNED NOT NULL COMMENT '路线课程 → route_course.id',
  `completed_at` DATETIME NOT NULL COMMENT '完成时间（UTC）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_route_course_completion` (`student_id`, `route_course_id`),
  KEY `idx_route_course_completion_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员课程完成表';

-- ============================================================================
-- 3. 学习训练
-- ============================================================================

CREATE TABLE `practice_record` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` BIGINT UNSIGNED NOT NULL COMMENT '学员 → student.id',
  `question_id` BIGINT UNSIGNED NOT NULL COMMENT '题目 → question.id',
  `mode` TINYINT NOT NULL DEFAULT 1 COMMENT '练习模式：1 顺序 / 2 随机',
  `is_correct` TINYINT NOT NULL DEFAULT 0 COMMENT '是否正确：1 对 / 0 错',
  `duration_seconds` INT NULL COMMENT '该题已用时长（秒）',
  `practiced_at` DATETIME NOT NULL COMMENT '作答时间（UTC）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_practice_record_student_time` (`student_id`, `practiced_at`),
  KEY `idx_practice_record_student_question` (`student_id`, `question_id`),
  KEY `idx_practice_record_question` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='刷题作答明细表';

CREATE TABLE `wrong_question` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` BIGINT UNSIGNED NOT NULL COMMENT '学员 → student.id',
  `question_id` BIGINT UNSIGNED NOT NULL COMMENT '题目 → question.id',
  `error_count` INT NOT NULL DEFAULT 1 COMMENT '错误次数（≥3 高频 / =2 多次 / <2 偶尔，查询推导）',
  `corrected_count` INT NOT NULL DEFAULT 0 COMMENT '已纠正次数（连续答对 +1，达 3 置已掌握）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 待复习 / 2 已掌握',
  `last_wrong_at` DATETIME NULL COMMENT '最近答错时间（UTC）',
  `last_answer` TEXT NULL COMMENT '最近一次错误作答快照',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wrong_question` (`student_id`, `question_id`),
  KEY `idx_wrong_question_student_status` (`student_id`, `status`),
  KEY `idx_wrong_question_last_wrong` (`last_wrong_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='错题本表';

-- ============================================================================
-- 4. AI 面试
-- ============================================================================

CREATE TABLE `interview_record` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` BIGINT UNSIGNED NOT NULL COMMENT '学员 → student.id',
  `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '学科 → subject.id',
  `difficulty` TINYINT NOT NULL COMMENT '难度：1 简单 / 2 中等 / 3 困难',
  `question_count` INT NOT NULL COMMENT '配置的主问题数（3/5/8/10/15）',
  `overall_score` DECIMAL(3,1) NULL COMMENT '综合评分（已问主问题平均分 0.0-10.0）',
  `total_duration` INT NULL COMMENT '累计时长（秒）',
  `transcript_json` MEDIUMTEXT NULL COMMENT '完整对话 JSON（自我介绍/追问/主问题问答）',
  `started_at` DATETIME NOT NULL COMMENT '开始时间（UTC）',
  `completed_at` DATETIME NOT NULL COMMENT '完成时间（UTC）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_interview_record_student_time` (`student_id`, `created_at`),
  KEY `idx_interview_record_subject` (`subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试记录表（仅已完成会话落库）';

CREATE TABLE `interview_question_score` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `interview_record_id` BIGINT UNSIGNED NOT NULL COMMENT '面试记录 → interview_record.id',
  `question_order` INT NOT NULL COMMENT '第 N 题（从 1 起）',
  `question_id` BIGINT UNSIGNED NULL COMMENT '面试题 → interview_question.id（可空=快照题）',
  `question_text` TEXT NOT NULL COMMENT '题干快照（回放展示，不受原题修改影响）',
  `student_answer` TEXT NULL COMMENT '学员作答',
  `score` DECIMAL(3,1) NOT NULL COMMENT '本题得分（0.0-10.0）',
  `ai_feedback` TEXT NULL COMMENT 'AI 评分理由/反馈',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_interview_score_record` (`interview_record_id`, `question_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试逐题评分表';

CREATE TABLE `interview_report` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `interview_record_id` BIGINT UNSIGNED NOT NULL COMMENT '面试记录 → interview_record.id',
  `radar_json` TEXT NULL COMMENT '6 维能力分析（JSON）',
  `strengths` TEXT NULL COMMENT '优点',
  `weaknesses` TEXT NULL COMMENT '不足',
  `suggestions` TEXT NULL COMMENT '改进建议',
  `improvement_cards_json` TEXT NULL COMMENT '能力提升卡（推荐题目/课程/再次面试，JSON）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_report_record` (`interview_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试报告表（与面试记录 1:1）';

-- ============================================================================
-- 5. 系统管理
-- ============================================================================

CREATE TABLE `admin_user` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` VARCHAR(50) NOT NULL COMMENT '用户名（登录账号）',
  `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希',
  `mobile` VARCHAR(11) NULL COMMENT '手机号（常规用户必填，应用层校验；内置超管部署时配置）',
  `email` VARCHAR(100) NULL COMMENT '邮箱（选填）',
  `role_id` BIGINT UNSIGNED NOT NULL COMMENT '角色 → role.id（单角色）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 已启用 / 0 已禁用',
  `is_builtin` TINYINT NOT NULL DEFAULT 0 COMMENT '是否内置：1 是（不可删除/改角色）/ 0 否',
  `last_login_at` DATETIME NULL COMMENT '最后登录时间（UTC）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_user_username` (`username`),
  UNIQUE KEY `uk_admin_user_mobile` (`mobile`),
  KEY `idx_admin_user_role` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后台用户表';

CREATE TABLE `role` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(50) NOT NULL COMMENT '角色名称',
  `code` VARCHAR(50) NOT NULL COMMENT '角色编码',
  `description` VARCHAR(255) NULL COMMENT '描述',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色表';

CREATE TABLE `permission` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id` BIGINT UNSIGNED NULL COMMENT '父节点 → permission.id；NULL=组节点（两层级）',
  `name` VARCHAR(50) NOT NULL COMMENT '组名/权限点名',
  `code` VARCHAR(100) NOT NULL COMMENT '权限编码（如 question:view）',
  `type` TINYINT NOT NULL COMMENT '类型：1 组（菜单级）/ 2 操作点',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  `delete_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_permission_code` (`code`),
  KEY `idx_permission_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限表（9 组 33 项）';

CREATE TABLE `role_permission` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_id` BIGINT UNSIGNED NOT NULL COMMENT '角色 → role.id',
  `permission_id` BIGINT UNSIGNED NOT NULL COMMENT '权限 → permission.id',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`),
  KEY `idx_role_permission_permission` (`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色-权限关联表（全量覆盖，无逻辑删除）';

CREATE TABLE `operation_log` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '操作人 → admin_user.id',
  `username` VARCHAR(50) NOT NULL COMMENT '用户名快照',
  `action` VARCHAR(50) NOT NULL COMMENT '动作：登录/登出/新增/修改/删除/禁用启用/导出/其他',
  `target_type` VARCHAR(50) NOT NULL COMMENT '操作对象类型（中文枚举）',
  `target_name` VARCHAR(255) NOT NULL COMMENT '操作对象描述',
  `ip` VARCHAR(64) NOT NULL COMMENT 'IP 地址',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间（UTC）',
  PRIMARY KEY (`id`),
  KEY `idx_operation_log_user` (`user_id`),
  KEY `idx_operation_log_time` (`created_at`),
  KEY `idx_operation_log_action` (`action`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志表（审计，无逻辑删除，「清空」为物理删除）';

CREATE TABLE `system_setting` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key` VARCHAR(50) NOT NULL COMMENT '配置键',
  `config_value` TEXT NULL COMMENT '配置值（文本/JSON）',
  `remark` VARCHAR(255) NULL COMMENT '说明',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_system_setting_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统设置表（key-value，无删除接口）';

-- ============================================================================
-- 6. 种子数据
-- ============================================================================

-- 6.1 学科（8 个，需求 §3.8.1；图标/主题色为占位值，运营可在管理端调整）
INSERT INTO `subject`
  (`id`, `name`, `icon`, `description`, `theme_color`, `sort_order`, `created_at`, `updated_at`)
VALUES
  (1, 'AI应用与智能体开发', '🤖', '从提示词工程到多智能体协作，掌握 AI 应用落地的完整链路。', '#6366f1', 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (2, 'AI大模型开发', '🧠', '理解大模型底层原理，掌握微调、对齐与推理优化的工程方法。', '#8b5cf6', 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (3, 'AI具身智能机器人开发', '🦾', '连接感知、决策与执行，构建能理解并作用于物理世界的机器人系统。', '#0ea5e9', 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (4, 'AI嵌入式_机器人开发', '🔌', '在资源受限的硬件上运行智能算法，打通实时控制与端侧推理。', '#14b8a6', 4, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (5, 'AI测试', '🧪', '用工程化测试保障 AI 产品的质量、可靠性与安全性。', '#f59e0b', 5, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (6, 'AI运维', '🛠️', '用自动化与智能化手段保障服务稳定，从故障响应走向主动预防。', '#ef4444', 6, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (7, 'AI视觉设计', '🎨', '把审美与效率结合，用 AI 工具构建一致、可交付的视觉体验。', '#ec4899', 7, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (8, 'AI视频与短剧创作', '🎬', '从脚本到成片，用 AI 工作流完成有节奏、有情绪的短片创作。', '#f97316', 8, UTC_TIMESTAMP(), UTC_TIMESTAMP());

-- 6.2 预置角色（3 个；编码统一小写）
INSERT INTO `role` (`id`, `name`, `code`, `description`, `created_at`, `updated_at`) VALUES
  (1, '超级管理员', 'super_admin', '系统内置唯一账号，拥有全部权限。', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (2, '内容审核', 'content_reviewer', '只把关不生产：查看全部内容并审核题目，无增删改权限。', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (3, '运营人员', 'operator', '除系统管理、用户管理外的全部操作，含内容维护与学员管理，不具备审核权限。', UTC_TIMESTAMP(), UTC_TIMESTAMP());

-- 6.3 权限树：9 个组节点（id 1~9，system=8）+ 33 个叶子权限（9 组 33 项）
-- id 22（interviewbank:upload「文档解析上传」）已随 A-I06 下线删除，编号不复用（D4-17）
INSERT INTO `permission`
  (`id`, `parent_id`, `name`, `code`, `type`, `sort_order`, `created_at`, `updated_at`)
VALUES
  -- 组节点
  (1, NULL, '题库管理', 'question', 1, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (2, NULL, '面试题库管理', 'interviewbank', 1, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (3, NULL, '用户管理', 'user', 1, 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (4, NULL, '学习路线', 'route', 1, 4, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (5, NULL, '学员管理', 'student', 1, 5, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (6, NULL, '学科管理', 'subject', 1, 6, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (7, NULL, '课程库', 'course', 1, 7, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (8, NULL, '系统管理', 'system', 1, 8, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (9, NULL, '数据看板', 'dashboard', 1, 9, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 题库管理
  (11, 1, '查看', 'question:view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (12, 1, '新增', 'question:add', 2, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (13, 1, '编辑', 'question:edit', 2, 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (14, 1, '删除', 'question:delete', 2, 4, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (15, 1, '导入', 'question:import', 2, 5, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (16, 1, '导出', 'question:export', 2, 6, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (17, 1, '审核', 'question:audit', 2, 7, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 面试题库管理（id 22 已删除，不复用）
  (21, 2, '查看', 'interviewbank:view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (23, 2, '编辑', 'interviewbank:edit', 2, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (24, 2, '删除', 'interviewbank:delete', 2, 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (25, 2, '检索测试', 'interviewbank:search_test', 2, 4, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 用户管理
  (31, 3, '查看', 'user:view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (32, 3, '新增', 'user:add', 2, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (33, 3, '编辑', 'user:edit', 2, 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (34, 3, '禁用', 'user:disable', 2, 4, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 学习路线
  (41, 4, '查看', 'route:view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (42, 4, '新增', 'route:add', 2, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (43, 4, '编辑', 'route:edit', 2, 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (44, 4, '删除', 'route:delete', 2, 4, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 学员管理
  (51, 5, '查看', 'student:view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (52, 5, '编辑', 'student:edit', 2, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (53, 5, '删除', 'student:delete', 2, 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 学科管理
  (71, 6, '查看', 'subject:view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (72, 6, '新增', 'subject:add', 2, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (73, 6, '编辑', 'subject:edit', 2, 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (74, 6, '删除', 'subject:delete', 2, 4, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 课程库
  (75, 7, '查看', 'course:view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (76, 7, '新增', 'course:add', 2, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (77, 7, '编辑', 'course:edit', 2, 3, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (78, 7, '删除', 'course:delete', 2, 4, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 系统管理
  (61, 8, '日志查看', 'system:log_view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  (62, 8, '系统设置', 'system:setting', 2, 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()),

  -- 数据看板
  (79, 9, '查看', 'dashboard:view', 2, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP());

-- 6.4 角色-权限关联（组节点行表示「该组可见」）
-- 超级管理员：全部 9 组 + 33 项叶子
INSERT INTO `role_permission` (`role_id`, `permission_id`, `created_at`)
SELECT 1, `id`, UTC_TIMESTAMP() FROM `permission`;

-- 内容审核：查看全部内容 + 题目审核（7 个组节点 + 8 项叶子）
INSERT INTO `role_permission` (`role_id`, `permission_id`, `created_at`)
SELECT 2, `id`, UTC_TIMESTAMP() FROM `permission`
WHERE `code` IN (
  'question', 'question:view', 'question:audit',
  'interviewbank', 'interviewbank:view',
  'route', 'route:view',
  'student', 'student:view',
  'subject', 'subject:view',
  'course', 'course:view',
  'dashboard', 'dashboard:view'
);

-- 运营人员：除系统管理、用户管理、题目审核外的全部权限（7 个组节点 + 26 项叶子）
INSERT INTO `role_permission` (`role_id`, `permission_id`, `created_at`)
SELECT 3, `id`, UTC_TIMESTAMP() FROM `permission`
WHERE `code` NOT LIKE 'system:%'
  AND `code` <> 'system'
  AND `code` NOT LIKE 'user:%'
  AND `code` <> 'user'
  AND `code` <> 'question:audit';

-- 6.5 系统设置（4 项；除 site_name 外为空值，待运营在系统设置页填写）
INSERT INTO `system_setting` (`config_key`, `config_value`, `remark`, `created_at`, `updated_at`) VALUES
  ('site_name', '云枢智学', '平台名称（学员端导航/标题/页脚）', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('site_description', NULL, '平台描述（不参与学员端品牌联动）', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('logo_url', NULL, '平台 Logo（MinIO URL，空则前端回退内置标识）', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('default_avatar', NULL, '学员默认头像（MinIO URL）', UTC_TIMESTAMP(), UTC_TIMESTAMP());

-- 6.6 内置超级管理员（唯一账号；密码哈希为非法 BCrypt 占位值，
--     应用启动时按 APP_DEFAULT_PASSWORD 生成有效哈希，未配置则跳过并告警）
INSERT INTO `admin_user`
  (`id`, `username`, `password_hash`, `mobile`, `email`, `role_id`, `status`, `is_builtin`, `created_at`, `updated_at`)
VALUES
  (1, 'admin', 'PLACEHOLDER_NOT_INITIALIZED', NULL, NULL, 1, 1, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP());

-- 6.7 面试题主题词表：初始为空（03 §9-4；主题维护本轮暂缓 D4-21）
