package com.ht.cloud.utils;

import java.time.LocalDateTime;

import org.apache.commons.lang3.ObjectUtils;

import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;

/**
 * 
 * @author WangHuan
 * @date 2021年4月19日
 */
public class ServiceLogUtil {
	
	private static final String ERROR_INFO="service=%s type=%s description=%s content=%s,typeInfo=%s 参数错误:%s";
	
	public static SServiceLog getLogInfo(ServiceLogTypeEnum typeEnum,Object contentObj,Long typeInfo,Long satelliteId) {
		String content = JacksonUtil.toJsonString(contentObj);
		checkSuccess(typeEnum,content, typeInfo);
		SServiceLog log = new SServiceLog();
		log.setContent(content);
		log.setSatelliteId(satelliteId);
		log.setInsertTime(LocalDateTime.now());
		log.setService(typeEnum.getService());
		log.setType(typeEnum.getType());
		log.setTypeInfo(typeInfo);
		return log;
	}
	
	public static boolean checkSuccess(ServiceLogTypeEnum typeEnum,String content,Long typeInfo) {
		if(typeEnum.isNeedId() && ObjectUtils.isEmpty(typeInfo)) {
			throw new RuntimeException(getErrorInfo(typeEnum, content, typeInfo, "typeInfo"));
		}
		return true;
	}
	public static boolean isJsonFormat(String content) {
		try {
			JSONObject.parseObject(content);
		} catch (Exception e) {
			throw new RuntimeException("JsonFormat Error ");
		}
		return true;
	}
	private static String getErrorInfo(ServiceLogTypeEnum type,String content,Long typeInfo,String msg) {
		return String.format(ERROR_INFO, type.getService(),type.getType(),type.getDescription(),content,typeInfo,msg);
	}
}
