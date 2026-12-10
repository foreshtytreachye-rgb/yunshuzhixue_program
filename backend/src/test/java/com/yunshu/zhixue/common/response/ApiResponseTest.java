package com.yunshu.zhixue.common.response;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseTest {

    @Test
    void successUsesCodeZero() {
        ApiResponse<String> response = ApiResponse.ok("data");
        assertThat(response.code()).isZero();
        assertThat(response.message()).isEqualTo("ok");
        assertThat(response.data()).isEqualTo("data");
        assertThat(response.fieldErrors()).isNull();
        assertThat(response.fileErrors()).isNull();
    }

    @Test
    void errorCarriesBusinessCode() {
        ApiResponse<Void> response = ApiResponse.error(10001, "未认证");
        assertThat(response.code()).isEqualTo(10001);
        assertThat(response.message()).isEqualTo("未认证");
        assertThat(response.data()).isNull();
    }
}
