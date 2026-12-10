package com.yunshu.zhixue.modules.course.dto;

/** 课程关联学科项：第一个（primary=true）为主学科。 */
public record CourseSubjectItem(Long id, String name, boolean primary) {
}
