package com.yunshu.zhixue.security;

import java.util.Optional;

/** 管理端身份装载（X9）：每次请求按 sub 读取账号状态、角色与叶子权限。 */
public interface AdminIdentityProvider {
    Optional<LoginUser> load(Long adminUserId);
}
