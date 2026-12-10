package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.annotation.OperationLogRecord;
import com.yunshu.zhixue.modules.system.dto.PermissionGroupResponse;
import com.yunshu.zhixue.modules.system.dto.RoleCreateRequest;
import com.yunshu.zhixue.modules.system.dto.RolePermissionUpdateRequest;
import com.yunshu.zhixue.modules.system.dto.RoleResponse;
import com.yunshu.zhixue.modules.system.service.RoleService;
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

/** 角色权限（A-L01~A-L05，仅超级管理员）。 */
@RestController
@RequestMapping("/api/admin/v1")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping("/roles")
    public ApiResponse<List<RoleResponse>> list() {
        return ApiResponse.ok(roleService.list());
    }

    @PostMapping("/roles")
    @OperationLogRecord(action = "新增", targetType = "角色", targetName = "#request.name()")
    public ApiResponse<RoleResponse> create(@Valid @RequestBody RoleCreateRequest request) {
        return ApiResponse.ok(roleService.create(request));
    }

    @DeleteMapping("/roles/{id}")
    @OperationLogRecord(action = "删除", targetType = "角色", targetName = "@logTarget.roleName(#id)")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return ApiResponse.ok();
    }

    @GetMapping("/permissions/tree")
    public ApiResponse<List<PermissionGroupResponse>> permissionTree(
            @RequestParam(required = false) Long roleId) {
        return ApiResponse.ok(roleService.permissionTree(roleId));
    }

    @PutMapping("/roles/{id}/permissions")
    @OperationLogRecord(action = "修改", targetType = "权限", targetName = "@logTarget.roleName(#id)")
    public ApiResponse<Void> savePermissions(@PathVariable Long id,
                                             @Valid @RequestBody RolePermissionUpdateRequest request) {
        roleService.savePermissions(id, request);
        return ApiResponse.ok();
    }
}
