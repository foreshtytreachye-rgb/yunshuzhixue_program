package com.yunshu.zhixue.modules.question.dto;

/** 学员端学科查询行（P-B01）。 */
public class PortalSubjectRow {

    private Long id;
    private String name;
    private String description;
    private String icon;
    private String themeColor;
    private Long stageCount;
    private Integer sortOrder;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getThemeColor() {
        return themeColor;
    }

    public void setThemeColor(String themeColor) {
        this.themeColor = themeColor;
    }

    public Long getStageCount() {
        return stageCount;
    }

    public void setStageCount(Long stageCount) {
        this.stageCount = stageCount;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}
