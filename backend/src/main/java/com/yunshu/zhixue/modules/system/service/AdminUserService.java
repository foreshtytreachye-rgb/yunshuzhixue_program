package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.dto.RecentOperationResponse;
import com.yunshu.zhixue.modules.system.dto.ResetPasswordResponse;
import com.yunshu.zhixue.modules.system.dto.RoleOptionResponse;
import com.yunshu.zhixue.modules.system.dto.UserBatchDeleteRequest;
import com.yunshu.zhixue.modules.system.dto.UserBatchStatusRequest;
import com.yunshu.zhixue.modules.system.dto.UserCreateRequest;
import com.yunshu.zhixue.modules.system.dto.UserDetailResponse;
import com.yunshu.zhixue.modules.system.dto.UserResponse;
import com.yunshu.zhixue.modules.system.dto.UserUpdateRequest;
import com.yunshu.zhixue.modules.system.entity.AdminUser;
import com.yunshu.zhixue.modules.system.entity.OperationLog;
import com.yunshu.zhixue.modules.system.entity.Role;
import com.yunshu.zhixue.modules.system.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.system.mapper.OperationLogMapper;
import com.yunshu.zhixue.modules.system.mapper.RoleMapper;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 后台用户管理（A-M01~A-M09）。 */
@Service
public class AdminUserService {

    private static final String SUPER_ADMIN = "super_admin";

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final OperationLogMapper operationLogMapper;
    private final SystemSettingService settingService;
    private final PasswordEncoder passwordEncoder;
    private final String defaultPassword;

    public AdminUserService(AdminUserMapper adminUserMapper,
                            RoleMapper roleMapper,
                            OperationLogMapper operationLogMapper,
                            SystemSettingService settingService,
                            PasswordEncoder passwordEncoder,
                            @Value("${app.default-password:}") String defaultPassword) {
        this.adminUserMapper = adminUserMapper;
        this.roleMapper = roleMapper;
        this.operationLogMapper = operationLogMapper;
        this.settingService = settingService;
        this.passwordEncoder = passwordEncoder;
        this.defaultPassword = defaultPassword;
    }

    public PageResult<UserResponse> page(String keyword, Long roleId, Integer status,
                                         int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), 100);
        LambdaQueryWrapper<AdminUser> wrapper = Wrappers.lambdaQuery();
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            wrapper.and(item -> item.like(AdminUser::getUsername, value)
                    .or().like(AdminUser::getMobile, value));
        }
        if (roleId != null) {
            wrapper.eq(AdminUser::getRoleId, roleId);
        }
        if (status != null) {
            wrapper.eq(AdminUser::getStatus, status);
        }
        wrapper.orderByDesc(AdminUser::getCreatedAt).orderByDesc(AdminUser::getId);

        IPage<AdminUser> result = adminUserMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        Map<Long, Role> roles = roleMapper.selectList(Wrappers.emptyWrapper()).stream()
                .collect(Collectors.toMap(Role::getId, Function.identity()));
        List<UserResponse> list = result.getRecords().stream()
                .map(user -> toResponse(user, roles.get(user.getRoleId())))
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    @Transactional
    public UserResponse create(UserCreateRequest request) {
        Role role = requireRole(request.roleId());
        if (SUPER_ADMIN.equals(role.getCode())) {
            throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "不可新增超级管理员账号");
        }
        ensureUnique(request.username().trim(), request.mobile().trim(), null);

        AdminUser user = new AdminUser();
        user.setUsername(request.username().trim());
        user.setMobile(request.mobile().trim());
        user.setEmail(blankToNull(request.email()));
        user.setRoleId(role.getId());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setStatus(request.status());
        user.setIsBuiltin(0);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        try {
            adminUserMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            throw duplicateError(ex);
        }
        return toResponse(user, role);
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request) {
        AdminUser user = requireUser(id);
        Role role = requireRole(request.roleId());
        boolean builtin = Objects.equals(user.getIsBuiltin(), 1);
        Long currentId = currentUserId();

        if (builtin && !Objects.equals(user.getRoleId(), request.roleId())) {
            throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "内置账号角色不可修改");
        }
        if (!builtin && SUPER_ADMIN.equals(role.getCode())) {
            throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "不可将账号切换为超级管理员");
        }
        if (Objects.equals(id, currentId) && request.status() == 0) {
            throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "不可禁用当前登录账号");
        }
        ensureUnique(request.username().trim(), request.mobile().trim(), id);

        user.setUsername(request.username().trim());
        user.setMobile(request.mobile().trim());
        user.setEmail(blankToNull(request.email()));
        user.setRoleId(request.roleId());
        user.setStatus(request.status());
        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        }
        user.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        try {
            adminUserMapper.updateById(user);
        } catch (DuplicateKeyException ex) {
            throw duplicateError(ex);
        }
        return toResponse(user, role);
    }

    @Transactional
    public void batchStatus(UserBatchStatusRequest request) {
        Long currentId = currentUserId();
        for (Long id : request.ids()) {
            AdminUser user = requireUser(id);
            if (Objects.equals(id, currentId)) {
                throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "不可禁用当前登录账号");
            }
            if (Objects.equals(user.getIsBuiltin(), 1) && request.status() == 0) {
                throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "内置账号不可禁用");
            }
        }
        adminUserMapper.update(null, Wrappers.<AdminUser>lambdaUpdate()
                .in(AdminUser::getId, request.ids())
                .set(AdminUser::getStatus, request.status())
                .set(AdminUser::getUpdatedAt, LocalDateTime.now(ZoneOffset.UTC)));
    }

    @Transactional
    public void delete(Long id) {
        AdminUser user = requireUser(id);
        if (Objects.equals(id, currentUserId())) {
            throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "不可删除当前登录账号");
        }
        if (Objects.equals(user.getIsBuiltin(), 1)) {
            throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "内置账号不可删除");
        }
        adminUserMapper.deleteById(id);
    }

    @Transactional
    public void batchDelete(UserBatchDeleteRequest request) {
        Long currentId = currentUserId();
        for (Long id : request.ids()) {
            AdminUser user = requireUser(id);
            if (Objects.equals(id, currentId)) {
                throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "不可删除当前登录账号");
            }
            if (Objects.equals(user.getIsBuiltin(), 1)) {
                throw new BusinessException(ErrorCode.PROTECTED_ACCOUNT, "内置账号不可删除");
            }
        }
        adminUserMapper.deleteBatchIds(request.ids());
    }

    @Transactional
    public ResetPasswordResponse resetPassword(Long id) {
        AdminUser user = requireUser(id);
        if (defaultPassword == null || defaultPassword.isBlank()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "未配置默认密码，无法重置");
        }
        AdminUser update = new AdminUser();
        update.setId(user.getId());
        update.setPasswordHash(passwordEncoder.encode(defaultPassword));
        update.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        adminUserMapper.updateById(update);
        return new ResetPasswordResponse(defaultPassword);
    }

    public UserDetailResponse detail(Long id) {
        AdminUser user = requireUser(id);
        Role role = user.getRoleId() == null ? null : roleMapper.selectById(user.getRoleId());
        List<OperationLog> logs = operationLogMapper.selectList(Wrappers.<OperationLog>lambdaQuery()
                .eq(OperationLog::getUserId, id)
                .orderByDesc(OperationLog::getCreatedAt)
                .orderByDesc(OperationLog::getId)
                .last("LIMIT 10"));
        List<RecentOperationResponse> recent = logs.stream()
                .map(log -> new RecentOperationResponse(
                        log.getId(), log.getAction(), log.getTargetType(), log.getTargetName(), log.getCreatedAt()))
                .toList();
        return new UserDetailResponse(
                user.getId(),
                user.getUsername(),
                user.getMobile(),
                user.getEmail(),
                user.getRoleId(),
                role == null ? null : role.getName(),
                role == null ? null : role.getCode(),
                user.getStatus(),
                user.getIsBuiltin(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                settingService.get().defaultAvatar(),
                recent);
    }

    public List<RoleOptionResponse> roleOptions() {
        return roleMapper.selectList(Wrappers.<Role>lambdaQuery()
                        .ne(Role::getCode, SUPER_ADMIN)
                        .orderByAsc(Role::getId))
                .stream()
                .map(role -> new RoleOptionResponse(role.getId(), role.getName(), role.getCode()))
                .toList();
    }

    private void ensureUnique(String username, String mobile, Long excludeId) {
        LambdaQueryWrapper<AdminUser> usernameQuery = Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getUsername, username);
        LambdaQueryWrapper<AdminUser> mobileQuery = Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getMobile, mobile);
        if (excludeId != null) {
            usernameQuery.ne(AdminUser::getId, excludeId);
            mobileQuery.ne(AdminUser::getId, excludeId);
        }
        if (adminUserMapper.selectCount(usernameQuery) > 0) {
            throw new BusinessException(ErrorCode.ADMIN_NAME_TAKEN, "用户名已存在");
        }
        if (adminUserMapper.selectCount(mobileQuery) > 0) {
            throw new BusinessException(ErrorCode.ADMIN_MOBILE_TAKEN);
        }
    }

    private AdminUser requireUser(Long id) {
        AdminUser user = adminUserMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private Role requireRole(Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "角色不存在");
        }
        return role;
    }

    private Long currentUserId() {
        LoginUser user = SecurityUtils.requireUser();
        return user.id();
    }

    private BusinessException duplicateError(DuplicateKeyException ex) {
        String message = String.valueOf(ex.getMessage());
        if (message.contains("uk_admin_user_mobile")) {
            return new BusinessException(ErrorCode.ADMIN_MOBILE_TAKEN);
        }
        return new BusinessException(ErrorCode.ADMIN_NAME_TAKEN, "用户名已存在");
    }

    private UserResponse toResponse(AdminUser user, Role role) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getMobile(),
                user.getEmail(),
                user.getRoleId(),
                role == null ? null : role.getName(),
                role == null ? null : role.getCode(),
                user.getStatus(),
                user.getIsBuiltin(),
                user.getLastLoginAt(),
                user.getCreatedAt());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
