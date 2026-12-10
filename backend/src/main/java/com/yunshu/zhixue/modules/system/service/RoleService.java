package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.system.dto.PermissionGroupResponse;
import com.yunshu.zhixue.modules.system.dto.PermissionLeafResponse;
import com.yunshu.zhixue.modules.system.dto.RoleCreateRequest;
import com.yunshu.zhixue.modules.system.dto.RolePermissionUpdateRequest;
import com.yunshu.zhixue.modules.system.dto.RoleResponse;
import com.yunshu.zhixue.modules.system.entity.AdminUser;
import com.yunshu.zhixue.modules.system.entity.Permission;
import com.yunshu.zhixue.modules.system.entity.Role;
import com.yunshu.zhixue.modules.system.entity.RolePermission;
import com.yunshu.zhixue.modules.system.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.system.mapper.PermissionMapper;
import com.yunshu.zhixue.modules.system.mapper.RoleMapper;
import com.yunshu.zhixue.modules.system.mapper.RolePermissionMapper;
import com.yunshu.zhixue.security.SecurityUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 角色与权限（A-L01~A-L05），仅超级管理员可访问。 */
@Service
public class RoleService {

    private static final String SUPER_ADMIN = "super_admin";

    private final RoleMapper roleMapper;
    private final AdminUserMapper adminUserMapper;
    private final PermissionMapper permissionMapper;
    private final RolePermissionMapper rolePermissionMapper;

    public RoleService(RoleMapper roleMapper,
                       AdminUserMapper adminUserMapper,
                       PermissionMapper permissionMapper,
                       RolePermissionMapper rolePermissionMapper) {
        this.roleMapper = roleMapper;
        this.adminUserMapper = adminUserMapper;
        this.permissionMapper = permissionMapper;
        this.rolePermissionMapper = rolePermissionMapper;
    }

    public List<RoleResponse> list() {
        SecurityUtils.requireSuperAdmin();
        List<Role> roles = roleMapper.selectList(Wrappers.<Role>lambdaQuery().orderByAsc(Role::getId));
        return roles.stream().map(role -> {
            long userCount = adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery()
                    .eq(AdminUser::getRoleId, role.getId()));
            boolean superAdmin = SUPER_ADMIN.equals(role.getCode());
            List<String> permissions = superAdmin
                    ? permissionMapper.selectAllLeafCodes()
                    : permissionMapper.selectLeafCodesByRoleId(role.getId());
            return new RoleResponse(role.getId(), role.getName(), role.getCode(), role.getDescription(),
                    userCount, superAdmin, permissions);
        }).toList();
    }

    @Transactional
    public RoleResponse create(RoleCreateRequest request) {
        SecurityUtils.requireSuperAdmin();
        String code = request.code().trim();
        Role existing = roleMapper.selectOne(Wrappers.<Role>lambdaQuery()
                .eq(Role::getCode, code)
                .last("LIMIT 1"));
        if (existing != null) {
            throw new BusinessException(ErrorCode.ADMIN_NAME_TAKEN, "角色编码已存在");
        }
        Role role = new Role();
        role.setName(request.name().trim());
        role.setCode(code);
        role.setDescription(blankToNull(request.description()));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        role.setCreatedAt(now);
        role.setUpdatedAt(now);
        try {
            roleMapper.insert(role);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.ADMIN_NAME_TAKEN, "角色编码已存在");
        }
        return new RoleResponse(role.getId(), role.getName(), role.getCode(), role.getDescription(),
                0, false, List.of());
    }

    @Transactional
    public void delete(Long id) {
        SecurityUtils.requireSuperAdmin();
        Role role = requireRole(id);
        if (SUPER_ADMIN.equals(role.getCode())) {
            throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "超级管理员角色不可删除");
        }
        long userCount = adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getRoleId, id));
        if (userCount > 0) {
            throw new BusinessException(ErrorCode.ROLE_IN_USE);
        }
        roleMapper.deleteById(id);
    }

    public List<PermissionGroupResponse> permissionTree(Long roleId) {
        SecurityUtils.requireSuperAdmin();
        Set<Long> checkedIds = new HashSet<>();
        final boolean superAdmin;
        if (roleId == null) {
            superAdmin = false;
        } else {
            Role role = requireRole(roleId);
            superAdmin = SUPER_ADMIN.equals(role.getCode());
            if (!superAdmin) {
                rolePermissionMapper.selectList(Wrappers.<RolePermission>lambdaQuery()
                                .eq(RolePermission::getRoleId, roleId))
                        .forEach(item -> checkedIds.add(item.getPermissionId()));
            }
        }

        List<Permission> groups = permissionMapper.selectList(Wrappers.<Permission>lambdaQuery()
                .eq(Permission::getType, 1)
                .orderByAsc(Permission::getSortOrder)
                .orderByAsc(Permission::getId));
        List<Permission> leaves = permissionMapper.selectList(Wrappers.<Permission>lambdaQuery()
                .eq(Permission::getType, 2)
                .orderByAsc(Permission::getSortOrder)
                .orderByAsc(Permission::getId));
        Map<Long, List<Permission>> byParent = leaves.stream()
                .collect(Collectors.groupingBy(Permission::getParentId));

        List<PermissionGroupResponse> result = new ArrayList<>();
        for (Permission group : groups) {
            List<PermissionLeafResponse> items = byParent.getOrDefault(group.getId(), List.of()).stream()
                    .map(leaf -> new PermissionLeafResponse(
                            leaf.getId(),
                            leaf.getName(),
                            leaf.getCode(),
                            superAdmin || checkedIds.contains(leaf.getId())))
                    .toList();
            result.add(new PermissionGroupResponse(group.getId(), group.getName(), group.getCode(), items));
        }
        return result;
    }

    @Transactional
    public void savePermissions(Long roleId, RolePermissionUpdateRequest request) {
        SecurityUtils.requireSuperAdmin();
        Role role = requireRole(roleId);
        if (SUPER_ADMIN.equals(role.getCode())) {
            throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "超级管理员角色权限不可编辑");
        }

        List<Long> requestedIds = request.permissionIds() == null ? List.of() : request.permissionIds();
        List<Permission> leaves = requestedIds.isEmpty()
                ? List.of()
                : permissionMapper.selectList(Wrappers.<Permission>lambdaQuery()
                        .in(Permission::getId, new LinkedHashSet<>(requestedIds))
                        .eq(Permission::getType, 2));
        if (leaves.size() != new HashSet<>(requestedIds).size()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "权限项不合法");
        }

        Set<Long> groupIds = leaves.stream()
                .map(Permission::getParentId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        try {
            rolePermissionMapper.delete(Wrappers.<RolePermission>lambdaQuery()
                    .eq(RolePermission::getRoleId, roleId));
            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            for (Long groupId : groupIds) {
                insertRelation(roleId, groupId, now);
            }
            for (Permission leaf : leaves) {
                insertRelation(roleId, leaf.getId(), now);
            }
        } catch (DataAccessException ex) {
            throw new BusinessException(ErrorCode.PERMISSION_SAVE_FAILED);
        }
    }

    private void insertRelation(Long roleId, Long permissionId, LocalDateTime now) {
        RolePermission relation = new RolePermission();
        relation.setRoleId(roleId);
        relation.setPermissionId(permissionId);
        relation.setCreatedAt(now);
        rolePermissionMapper.insert(relation);
    }

    private Role requireRole(Long id) {
        Role role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "角色不存在");
        }
        return role;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
