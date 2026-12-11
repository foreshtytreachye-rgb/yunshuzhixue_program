package com.yunshu.zhixue.modules.system.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.service.ImageStorageService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/** 学员端头像上传（P-M05）。 */
@RestController
@RequestMapping("/api/portal/v1/files")
public class PortalFileController {

    private final ImageStorageService imageStorageService;

    public PortalFileController(ImageStorageService imageStorageService) {
        this.imageStorageService = imageStorageService;
    }

    @PostMapping("/avatar")
    public ApiResponse<Map<String, String>> uploadAvatar(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(Map.of("url", imageStorageService.uploadImage(file)));
    }
}
