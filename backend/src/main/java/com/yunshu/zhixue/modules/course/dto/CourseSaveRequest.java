package com.yunshu.zhixue.modules.course.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 新增 / 编辑课程（A-C03 / A-C04）。
 *
 * <p>{@code subjectIds} 为有序学科 id 列表：第一个为主学科，其余为关联学科；
 * 空列表或仅含 {@code 0} 表示「其他学科」（主学科为空）。
 * 编辑时 {@code null} = 不修改学科关联，空列表 = 清空。</p>
 */
public record CourseSaveRequest(
        @NotBlank(message = "请输入课程名称")
        @Size(max = 100, message = "课程名称不能超过 100 个字符")
        String name,

        @Size(max = 500, message = "封面 URL 不能超过 500 个字符")
        String coverUrl,

        @NotNull(message = "请输入课程时长")
        @Min(value = 0, message = "课程时长不能为负数")
        @Max(value = 1000000, message = "课程时长超出范围")
        Integer durationMinutes,

        @Min(value = 1, message = "课程来源不合法")
        @Max(value = 2, message = "课程来源不合法")
        Integer source,

        @Size(max = 500, message = "课程链接不能超过 500 个字符")
        String link,

        @Size(max = 20, message = "BV 号不能超过 20 个字符")
        String bvid,

        List<Long> subjectIds
) {
}
