package com.yunshu.zhixue.modules.question.dto;

/** 选项入参（按数组顺序落库 A、B、C…）。 */
public record QuestionOptionInput(String text, Boolean correct) {
}
