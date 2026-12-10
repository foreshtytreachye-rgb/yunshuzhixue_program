package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.WebRequestUtils;
import com.yunshu.zhixue.modules.system.dto.OperationLogResponse;
import com.yunshu.zhixue.modules.system.entity.OperationLog;
import com.yunshu.zhixue.modules.system.mapper.OperationLogMapper;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.SecurityUtils;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** 操作日志（A-G01~A-G04）。 */
@Service
public class OperationLogService {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final int EXPORT_LIMIT = 10000;

    private final OperationLogMapper operationLogMapper;

    public OperationLogService(OperationLogMapper operationLogMapper) {
        this.operationLogMapper = operationLogMapper;
    }

    public PageResult<OperationLogResponse> page(String keyword, String operationType,
                                                 LocalDate startDate, LocalDate endDate,
                                                 int page, int pageSize) {
        LambdaQueryWrapper<OperationLog> wrapper = buildWrapper(keyword, operationType, startDate, endDate);
        wrapper.orderByDesc(OperationLog::getCreatedAt).orderByDesc(OperationLog::getId);
        IPage<OperationLog> result = operationLogMapper.selectPage(new Page<>(page, pageSize), wrapper);
        List<OperationLogResponse> list = result.getRecords().stream().map(this::toResponse).toList();
        return new PageResult<>(list, result.getTotal(), page, pageSize);
    }

    public OperationLogResponse detail(Long id) {
        OperationLog log = operationLogMapper.selectById(id);
        if (log == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return toResponse(log);
    }

    public void export(String keyword, String operationType, LocalDate startDate, LocalDate endDate,
                       HttpServletResponse response) throws IOException {
        LambdaQueryWrapper<OperationLog> wrapper = buildWrapper(keyword, operationType, startDate, endDate);
        wrapper.orderByDesc(OperationLog::getCreatedAt).orderByDesc(OperationLog::getId);
        wrapper.last("LIMIT " + EXPORT_LIMIT);
        List<OperationLog> logs = operationLogMapper.selectList(wrapper);

        String filename = "操作日志_" + LocalDateTime.now(SHANGHAI).format(FILE_TIME) + ".csv";
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"operation-logs.csv\"; filename*=UTF-8''" + encoded);

        PrintWriter writer = response.getWriter();
        writer.write('﻿');
        writer.println("日志ID,操作人,操作,对象类型,对象名称,IP地址,操作时间");
        for (OperationLog log : logs) {
            writer.println(String.join(",",
                    csv(log.getId()),
                    csv(log.getUsername()),
                    csv(log.getAction()),
                    csv(log.getTargetType()),
                    csv(log.getTargetName()),
                    csv(log.getIp()),
                    csv(log.getCreatedAt() == null ? "" : log.getCreatedAt().toString())));
        }
        writer.flush();
    }

    /** 清空日志：物理删除后写入一条留痕记录（X7）。 */
    @Transactional
    public void clear() {
        LoginUser user = SecurityUtils.requireUser();
        operationLogMapper.deleteAll();
        OperationLog trace = new OperationLog();
        trace.setUserId(user.id());
        trace.setUsername(user.account());
        trace.setAction("删除");
        trace.setTargetType("操作日志");
        trace.setTargetName("全部日志");
        trace.setIp(WebRequestUtils.clientIp());
        trace.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        operationLogMapper.insert(trace);
    }

    private LambdaQueryWrapper<OperationLog> buildWrapper(String keyword, String operationType,
                                                          LocalDate startDate, LocalDate endDate) {
        LambdaQueryWrapper<OperationLog> wrapper = Wrappers.lambdaQuery();
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            wrapper.and(item -> item
                    .like(OperationLog::getUsername, value)
                    .or().like(OperationLog::getAction, value)
                    .or().like(OperationLog::getTargetName, value));
        }
        List<String> actions = mapOperationType(operationType);
        if (!actions.isEmpty()) {
            wrapper.in(OperationLog::getAction, actions);
        }
        if (startDate != null) {
            wrapper.ge(OperationLog::getCreatedAt, toUtcStart(startDate));
        }
        if (endDate != null) {
            wrapper.lt(OperationLog::getCreatedAt, toUtcStart(endDate.plusDays(1)));
        }
        return wrapper;
    }

    /** 7 组筛选标签 → action 集合（附录 C）。 */
    private List<String> mapOperationType(String operationType) {
        if (operationType == null || operationType.isBlank() || "全部".equals(operationType)) {
            return List.of();
        }
        return switch (operationType) {
            case "登录" -> List.of("登录");
            case "新增|创建|上传" -> List.of("新增");
            case "修改|更新|编辑" -> List.of("修改");
            case "删除" -> List.of("删除");
            case "禁用|启用" -> List.of("禁用启用");
            case "其他" -> List.of("登出", "导出", "其他");
            default -> List.of();
        };
    }

    /** 日期按 Asia/Shanghai 日界，落库为 UTC。 */
    private LocalDateTime toUtcStart(LocalDate date) {
        return date.atStartOfDay(SHANGHAI).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    private String csv(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private OperationLogResponse toResponse(OperationLog log) {
        return new OperationLogResponse(
                log.getId(),
                log.getUserId(),
                log.getUsername(),
                log.getAction(),
                log.getTargetType(),
                log.getTargetName(),
                log.getIp(),
                log.getCreatedAt());
    }
}
