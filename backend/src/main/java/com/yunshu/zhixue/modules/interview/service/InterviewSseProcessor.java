package com.yunshu.zhixue.modules.interview.service;

import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewAnswerRequest;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewTurnResponse;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * 面试逐轮对话 SSE 处理器：status → token（AI 过渡语分片）→ next（追问/下一主问题/结束）。
 * 面试中不评分；结束面试后由 P-I04 统一批量评分并生成报告。
 */
@Component
public class InterviewSseProcessor {

    private static final Logger log = LoggerFactory.getLogger(InterviewSseProcessor.class);
    private static final long EMITTER_TIMEOUT_MILLIS = 180_000L;
    private static final int TOKEN_CHUNK_SIZE = 12;
    private static final long TOKEN_DELAY_MILLIS = 25L;

    private final PortalInterviewService interviewService;
    private final ExecutorService executor = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "interview-sse");
        thread.setDaemon(true);
        return thread;
    });
    private final ScheduledExecutorService heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "interview-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    public InterviewSseProcessor(PortalInterviewService interviewService) {
        this.interviewService = interviewService;
    }

    public SseEmitter createEmitter(Long studentId, String sessionId, PortalInterviewAnswerRequest request) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MILLIS);
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> emitter.complete());
        executor.submit(() -> process(emitter, studentId, sessionId, request));
        return emitter;
    }

    private void process(SseEmitter emitter, Long studentId, String sessionId,
                         PortalInterviewAnswerRequest request) {
        ScheduledFuture<?> heartbeat = heartbeatScheduler.scheduleAtFixedRate(() -> {
            try {
                emitter.send(SseEmitter.event().comment("keep-alive"));
            } catch (Exception ignored) {
                // 客户端断开后由 send 失败自然结束
            }
        }, 15, 15, TimeUnit.SECONDS);
        try {
            send(emitter, "status", Map.of("phase", "analyzing"));
            PortalInterviewTurnResponse response = interviewService.turn(studentId, sessionId, request);
            streamTokens(emitter, response.reply());
            send(emitter, "next", response);
            emitter.complete();
        } catch (BusinessException ex) {
            sendError(emitter, ex.errorCode().code(), ex.getMessage());
        } catch (Exception ex) {
            log.warn("面试 SSE 对话失败: {}", ex.getMessage());
            sendError(emitter, ErrorCode.INTERNAL_ERROR.code(), "AI 面试官暂不可用，请稍后重试");
        } finally {
            heartbeat.cancel(false);
        }
    }

    private void streamTokens(SseEmitter emitter, String feedback) throws Exception {
        String text = feedback == null || feedback.isBlank() ? "好的，我们继续。" : feedback;
        for (int index = 0; index < text.length(); index += TOKEN_CHUNK_SIZE) {
            String delta = text.substring(index, Math.min(text.length(), index + TOKEN_CHUNK_SIZE));
            send(emitter, "token", Map.of("delta", delta));
            Thread.sleep(TOKEN_DELAY_MILLIS);
        }
    }

    private void send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (Exception ex) {
            throw new IllegalStateException("SSE 发送失败", ex);
        }
    }

    private void sendError(SseEmitter emitter, int code, String message) {
        try {
            send(emitter, "error", Map.of("code", code, "message", message));
            emitter.complete();
        } catch (Exception ignored) {
            emitter.completeWithError(new IllegalStateException("SSE 错误发送失败"));
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
        heartbeatScheduler.shutdownNow();
    }
}
