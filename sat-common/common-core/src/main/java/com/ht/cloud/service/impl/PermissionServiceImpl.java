package com.ht.cloud.service.impl;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.PermissionService;
import com.ht.cloud.utils.ThreadUtil;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.RequestMappingInfoHandlerMapping;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class PermissionServiceImpl implements PermissionService {

    @Value("${spring.application.name}")
    private String serverName;

    @Autowired
    private IRedisService redisService;

    @PostConstruct
    public void init() {
        if (!"sat-gateway".equals(serverName) && !"sat-customized-23".equals(serverName)) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                /*等待redis加载完成，避免阻塞*/
                ThreadUtil.safeSleep(5000);
                try {
                    scanPermissionList();
                } catch (Exception e) {
                    log.error("{} 扫描失败 ", serverName);
                    e.printStackTrace();
                }
            });
        }
    }

    @Override
    public void scanPermissionList() {
        log.info("开始扫描 {}", serverName);
        Map<String, List<String>> permissionMap = new HashMap<>();
        RequestMappingInfoHandlerMapping mapping = SpringUtil.getBean("requestMappingHandlerMapping", RequestMappingInfoHandlerMapping.class);
        Map<RequestMappingInfo, HandlerMethod> handlerMethods = mapping.getHandlerMethods();
        handlerMethods.forEach((info, method) -> {
            SaCheckPermission saCheckPermission = method.getMethodAnnotation(SaCheckPermission.class);
            if (ObjectUtil.isNotNull(saCheckPermission)) {
                String reqUrl = info.getPathPatternsCondition().getPatterns().stream().findFirst().get().getPatternString();
                permissionMap.put(reqUrl, Arrays.asList(saCheckPermission.value()));
            }
        });
        redisService.hSet(RedisGlobalConstant.HASH_SMC_BASIC_PERMISSION_RESOURCE, serverName, permissionMap);
        log.info("扫描完成 {},扫描结果 {}", serverName, permissionMap);
    }

}
