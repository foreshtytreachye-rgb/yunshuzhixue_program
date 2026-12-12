package com.yunshu.zhixue.modules.question.dto;

/** 判分用选项（含正确标记，仅供服务端判分，不直接下发）。 */
public record PortalGradingOption(String key, String text, boolean correct) {
}
