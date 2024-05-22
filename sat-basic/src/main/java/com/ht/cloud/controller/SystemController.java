package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.sys.LogoConfigDto;
import com.ht.cloud.model.entity.DEnumerate;
import com.ht.cloud.model.entity.SUser;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRRoleService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.ExtendedStpUtil;
import com.ht.cloud.utils.HWOBSUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;


@Slf4j
@RestController
@RequestMapping("system")
public class SystemController {

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IRRoleService roleService;

    @Autowired
    private ISUserService userService;

    @SaCheckPermission(value = "logo:display")
    @GetMapping("/logoConfigInfo")
    public CommonResponse<List<LogoConfigDto>> logoConfigInfo() {
        SUser loginUser = ExtendedStpUtil.getLoginInfo();
        boolean isAdmin = roleService.isAdmin(ExtendedStpUtil.getLoginInfo().getId());
        List<LogoConfigDto> dbConfigList = JacksonUtil.jsonToList(enumerateService.getValue("SYSTEM_LOGO_CFG"), LogoConfigDto.class);
        if (!isAdmin) {
            dbConfigList.removeIf(item -> item.equals(loginUser.getSource()));
            return CommonResponse.success(dbConfigList);
        }
        Map<String, LogoConfigDto> logoSourceMap = dbConfigList.stream().collect(Collectors.toMap(LogoConfigDto::getSource, Function.identity()));
        Set<String> allSourceSet = userService.lambdaQuery().select(SUser::getSource).isNotNull(SUser::getSource).list().stream().map(SUser::getSource).collect(Collectors.toSet());
        allSourceSet.forEach(source -> {
            if (!logoSourceMap.containsKey(source)) {
                dbConfigList.add(new LogoConfigDto(source));
            }
        });
        Collections.sort(dbConfigList, Comparator.comparing(LogoConfigDto::getSource));
        return CommonResponse.success(dbConfigList);
    }

    @SaCheckPermission(value = "logo:display")
    @PostMapping("/updateLogoConfig")
    public CommonResponse<String> addFile(
            @RequestParam String source,
            @RequestParam boolean isScreen,
            MultipartFile file) {
        SUser loginUser = ExtendedStpUtil.getLoginInfo();
        boolean isAdmin = roleService.isAdmin(ExtendedStpUtil.getLoginInfo().getId());
        /*  来源不匹配 */
        if (!isAdmin && !loginUser.getSource().equals(source)) {
            return CommonResponse.error("无权限修改");
        }
        List<LogoConfigDto> dbConfigList = JacksonUtil.jsonToList(enumerateService.getValue("SYSTEM_LOGO_CFG"), LogoConfigDto.class);
        Map<String, LogoConfigDto> logoSourceMap = dbConfigList.stream().collect(Collectors.toMap(LogoConfigDto::getSource, Function.identity()));
        LogoConfigDto configDto = logoSourceMap.get(source);
        if (ObjectUtil.isNull(configDto)) {
            configDto = new LogoConfigDto(source);
            dbConfigList.add(configDto);
        }
        Collections.sort(dbConfigList, Comparator.comparing(LogoConfigDto::getSource));
        /* 文件写入  */
        if (ObjectUtil.isNotNull(file)) {
            File tempFile = new File(ServiceUtil.util.getTempPath()
                    + File.separator + IdUtil.getSnowflake().nextIdStr() + file.getOriginalFilename());
            try {
                file.transferTo(tempFile);
                log.info("接收成功", file.getOriginalFilename(), tempFile.getPath());
                String bucketFilePath = "sat-manager/system/" + source + "/" + tempFile.getName();
                HWOBSUtil.OBSResult res = HWOBSUtil.multipartUpload("common-assets", bucketFilePath, tempFile);
                String downloadUrl = res.getObjectUrl();
                if (isScreen) {
                    configDto.setScreenLogo(downloadUrl);
                } else {
                    configDto.setMenuLogo(downloadUrl);
                }
                tempFile.deleteOnExit();
            } catch (IOException e) {
                log.error("报告上传失败！", e);
            }
            enumerateService.lambdaUpdate().eq(DEnumerate::getLabel, "SYSTEM_LOGO_CFG")
                    .set(DEnumerate::getValue, JacksonUtil.toJsonString(dbConfigList)).update();
        }
        return CommonResponse.success();
    }

}