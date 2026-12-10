package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.annotation.OperationLogRecord;
import com.yunshu.zhixue.modules.system.dto.ResetPasswordResponse;
import com.yunshu.zhixue.modules.system.dto.RoleOptionResponse;
import com.yunshu.zhixue.modules.system.dto.UserBatchDeleteRequest;
import com.yunshu.zhixue.modules.system.dto.UserBatchStatusRequest;
import com.yunshu.zhixue.modules.system.dto.UserCreateRequest;
import com.yunshu.zhixue.modules.system.dto.UserDetailResponse;
import com.yunshu.zhixue.modules.system.dto.UserResponse;
import com.yunshu.zhixue.modules.system.dto.UserUpdateRequest;
import com.yunshu.zhixue.modules.system.service.AdminUserService;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 用户管理（A-M01~A-M09）。 */
@RestController
@RequestMapping("/api/admin/v1/users")
public class AdminUserController {

    private final AdminUserService userService;

    public AdminUserController(AdminUserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @RequirePermission("user:view")
    public ApiResponse<PageResult<UserResponse>> page(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(userService.page(keyword, roleId, status, page, pageSize));
    }

    @PostMapping
    @RequirePermission("user:add")
    @OperationLogRecord(action = "新增", targetType = "后台用户", targetName = "#request.username()")
    public ApiResponse<UserResponse> create(@Valid @RequestBody UserCreateRequest request) {
        return ApiResponse.ok(userService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("user:edit")
    @OperationLogRecord(action = "修改", targetType = "后台用户", targetName = "@logTarget.userName(#id)")
    public ApiResponse<UserResponse> update(@PathVariable Long id,
                                            @Valid @RequestBody UserUpdateRequest request) {
        return ApiResponse.ok(userService.update(id, request));
    }

    @PutMapping("/batch-status")
    @RequirePermission("user:edit")
    @OperationLogRecord(action = "禁用启用", targetType = "后台用户",
            targetName = "#request.ids().size() + ' 个用户'")
    public ApiResponse<Void> batchStatus(@Valid @RequestBody UserBatchStatusRequest request) {
        userService.batchStatus(request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("user:disable")
    @OperationLogRecord(action = "删除", targetType = "后台用户", targetName = "@logTarget.userName(#id)")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return ApiResponse.ok();
    }

    @DeleteMapping("/batch")
    @RequirePermission("user:disable")
    @OperationLogRecord(action = "删除", targetType = "后台用户",
            targetName = "#request.ids().size() + ' 个用户'")
    public ApiResponse<Void> batchDelete(@Valid @RequestBody UserBatchDeleteRequest request) {
        userService.batchDelete(request);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/reset-password")
    @RequirePermission("user:edit")
    @OperationLogRecord(action = "修改", targetType = "后台用户", targetName = "@logTarget.userName(#id) + ' 重置密码'")
    public ApiResponse<ResetPasswordResponse> resetPassword(@PathVariable Long id) {
        return ApiResponse.ok(userService.resetPassword(id));
    }

    @GetMapping("/{id}/detail")
    @RequirePermission("user:view")
    public ApiResponse<UserDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(userService.detail(id));
    }

    @GetMapping("/role-options")
    @RequirePermission("user:view")
    public ApiResponse<List<RoleOptionResponse>> roleOptions() {
        return ApiResponse.ok(userService.roleOptions());
    }
}
