package com.yunshu.zhixue.modules.route.dto;

/** 学员端路线课程查询行（route_course JOIN course，含完成判定所需字段）。 */
public class PortalRouteCourseRow {

    private Long routeCourseId;
    private Long routeId;
    private Long courseId;
    private String name;
    private String bvid;
    private Integer durationMinutes;
    private Integer source;
    private String coverUrl;
    private Integer sortOrder;

    public Long getRouteCourseId() {
        return routeCourseId;
    }

    public void setRouteCourseId(Long routeCourseId) {
        this.routeCourseId = routeCourseId;
    }

    public Long getRouteId() {
        return routeId;
    }

    public void setRouteId(Long routeId) {
        this.routeId = routeId;
    }

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getBvid() {
        return bvid;
    }

    public void setBvid(String bvid) {
        this.bvid = bvid;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public Integer getSource() {
        return source;
    }

    public void setSource(Integer source) {
        this.source = source;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}
