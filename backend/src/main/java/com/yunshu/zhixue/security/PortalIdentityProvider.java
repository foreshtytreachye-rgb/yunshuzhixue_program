package com.yunshu.zhixue.security;

import java.util.Optional;

/** 学员端身份装载：每次请求按 sub 回查学员状态（禁用/删除即时生效，04 §2.8 注 3）。 */
public interface PortalIdentityProvider {

    Optional<LoginUser> load(Long studentId);
}
