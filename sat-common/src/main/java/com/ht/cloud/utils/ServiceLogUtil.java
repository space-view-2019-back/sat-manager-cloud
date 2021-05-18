package com.ht.cloud.utils;


import java.time.LocalDateTime;

import org.apache.commons.lang3.ObjectUtils;

import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;

import lombok.extern.slf4j.Slf4j;


/**
 * @author WangHuan
 * @date 2021年4月19日
 */
@Slf4j
public class ServiceLogUtil {


    private static final String ERROR_INFO = "service=%s type=%s description=%s content=%s,typeInfo=%s 参数错误:%s";

    public static SServiceLog getLogInfo(ServiceLogTypeEnum typeEnum, Object content, Number typeInfo, Long satelliteId) {
        Long typeInfoL;
        if (typeInfo == null) {
            typeInfoL = null;
        } else {
            typeInfoL = Long.valueOf(typeInfo.toString());
        }
        /* 可直接传递消息或对象 */
        String logContent;
        if (content instanceof String) {
            logContent = (String) content;
        } else {
            logContent = JacksonUtil.toJsonString(content);
        }

        /* 消息校验 */
        if (!checkSuccess(typeEnum, logContent, typeInfoL)) {
            // 若消息不合规 返回空对象，由consumer做忽略处理
            return null;
        }
        /* 构建SServiceLog对象 */
        SServiceLog log = new SServiceLog();
        log.setContent(logContent);
        log.setInsertTime(LocalDateTime.now());
        log.setService(typeEnum.getService());
        log.setType(typeEnum.getType());
        log.setTypeInfo(typeEnum.isNeedId() ? typeInfoL : null);
        log.setSatelliteId(satelliteId);
        return log;
    }
    
    public static SServiceLog getLogInfo(ServiceLogTypeEnum typeEnum, Object content, Number typeInfo, Long satelliteId,Long userId) {
    	SServiceLog log =  getLogInfo(typeEnum, content, typeInfo, satelliteId);
    	log.setOperateUserId(userId);
    	return log;
    }

    public static boolean checkSuccess(ServiceLogTypeEnum typeEnum, String content, Long typeInfo) {
        if (StrUtil.isBlank(content)) {
            return false;
        }

        if (typeEnum.isNeedId() && ObjectUtils.isEmpty(typeInfo)) {
            log.error(getErrorInfo(typeEnum, content, typeInfo, "typeInfo"));
            return false;
        }
        return true;
    }

    public static boolean isJsonFormat(String content) {
        try {
            JSONObject.parseObject(content);
        } catch (Exception e) {
        	log.error("JsonFormat Error ");
            return false;
        }
        return true;
    }

    private static String getErrorInfo(ServiceLogTypeEnum type, String content, Long typeInfo, String msg) {
        return String.format(ERROR_INFO, type.getService(), type.getType(), type.getDescription(), content, typeInfo, msg);
    }
}
