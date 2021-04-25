package com.ht.cloud.utils;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.ht.cloud.bo.UserInfo;
import com.ht.cloud.constant.AuthConstant;

public class UserUtils {

	public static UserInfo currentUser() {
		HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes())
				.getRequest();
		String userInfo = request.getHeader(AuthConstant.USER_TOKEN_HEADER);
		if (StringUtils.isNotEmpty(userInfo)) {
			return JacksonUtil.parseObject(userInfo, UserInfo.class);
		}
		return null;
	}

}
