package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.system.dto.SettingsResponse;
import com.yunshu.zhixue.modules.system.dto.UpdateSettingsRequest;
import com.yunshu.zhixue.modules.system.entity.SystemSetting;
import com.yunshu.zhixue.modules.system.mapper.SystemSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 系统设置（A-T01~A-T03）：key-value upsert，空白值统一存 NULL。 */
@Service
public class SystemSettingService {

    public static final String DEFAULT_SITE_NAME = "云枢智学";

    private static final String KEY_SITE_NAME = "site_name";
    private static final String KEY_SITE_DESCRIPTION = "site_description";
    private static final String KEY_LOGO_URL = "logo_url";
    private static final String KEY_DEFAULT_AVATAR = "default_avatar";

    private final SystemSettingMapper settingMapper;

    public SystemSettingService(SystemSettingMapper settingMapper) {
        this.settingMapper = settingMapper;
    }

    public SettingsResponse get() {
        Map<String, String> values = loadMap();
        String siteName = values.get(KEY_SITE_NAME);
        return new SettingsResponse(
                siteName == null || siteName.isBlank() ? DEFAULT_SITE_NAME : siteName,
                values.get(KEY_SITE_DESCRIPTION),
                values.get(KEY_LOGO_URL),
                values.get(KEY_DEFAULT_AVATAR));
    }

    @Transactional
    public SettingsResponse update(UpdateSettingsRequest request) {
        upsert(KEY_SITE_NAME, request.siteName().trim(), "平台名称");
        upsert(KEY_SITE_DESCRIPTION, blankToNull(request.siteDescription()), "平台描述");
        upsert(KEY_LOGO_URL, validateImageUrl(request.logoUrl(), "Logo"), "平台 Logo");
        upsert(KEY_DEFAULT_AVATAR, validateImageUrl(request.defaultAvatar(), "默认头像"), "默认头像");
        return get();
    }

    @Transactional
    public SettingsResponse reset() {
        upsert(KEY_SITE_NAME, DEFAULT_SITE_NAME, "平台名称");
        upsert(KEY_SITE_DESCRIPTION, null, "平台描述");
        upsert(KEY_LOGO_URL, null, "平台 Logo");
        upsert(KEY_DEFAULT_AVATAR, null, "默认头像");
        return get();
    }

    private Map<String, String> loadMap() {
        List<SystemSetting> settings = settingMapper.selectList(Wrappers.emptyWrapper());
        Map<String, String> values = new HashMap<>();
        for (SystemSetting setting : settings) {
            values.put(setting.getConfigKey(), setting.getConfigValue());
        }
        return values;
    }

    private void upsert(String key, String value, String remark) {
        SystemSetting existing = settingMapper.selectOne(Wrappers.<SystemSetting>lambdaQuery()
                .eq(SystemSetting::getConfigKey, key)
                .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (existing == null) {
            SystemSetting entity = new SystemSetting();
            entity.setConfigKey(key);
            entity.setConfigValue(value);
            entity.setRemark(remark);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            settingMapper.insert(entity);
            return;
        }
        SystemSetting update = new SystemSetting();
        update.setId(existing.getId());
        settingMapper.update(null, Wrappers.<SystemSetting>lambdaUpdate()
                .eq(SystemSetting::getId, existing.getId())
                .set(SystemSetting::getConfigValue, value)
                .set(SystemSetting::getRemark, remark)
                .set(SystemSetting::getUpdatedAt, now));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String validateImageUrl(String value, String field) {
        String normalized = blankToNull(value);
        if (normalized != null && !normalized.startsWith("/files/")) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, field + " 必须为站内 /files 链接");
        }
        return normalized;
    }
}
