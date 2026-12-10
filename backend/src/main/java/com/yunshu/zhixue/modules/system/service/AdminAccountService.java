package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.AdminAccount;

import java.util.Optional;

/**
 * 后台账号查询与维护（system 模块对外能力）。
 * 认证模块（auth）与安全管理只通过本接口访问账号/角色/权限数据。
 */
public interface AdminAccountService {

    /** 按用户名优先、手机号兜底查找未删除账号。 */
    Optional<AdminAccount> findByAccount(String account);

    Optional<AdminAccount> findById(Long id);

    void updateLastLogin(Long id);

    /** 内置管理员仍为占位哈希时，用配置默认密码生成有效 BCrypt 哈希。 */
    void initializeBuiltinPassword(String rawPassword);
}
