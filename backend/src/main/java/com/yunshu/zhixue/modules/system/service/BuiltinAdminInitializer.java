package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.AdminAccount;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 启动时初始化内置管理员密码（03 §9-5 / 04 Q9）。 */
@Component
public class BuiltinAdminInitializer implements ApplicationRunner {

    private final AdminAccountService accountService;
    private final String defaultPassword;

    public BuiltinAdminInitializer(AdminAccountService accountService,
                                   @Value("${app.default-password:}") String defaultPassword) {
        this.accountService = accountService;
        this.defaultPassword = defaultPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        accountService.initializeBuiltinPassword(defaultPassword);
    }
}
