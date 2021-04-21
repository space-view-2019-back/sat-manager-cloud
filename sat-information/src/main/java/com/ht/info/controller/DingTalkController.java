package com.ht.info.controller;

import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ErrorResponseEnum;
import com.ht.cloud.response.Response;
import com.ht.cloud.utils.ResponseUtil;
import com.ht.info.service.IDEnumerateService;

import cn.hutool.core.util.ObjectUtil;

@RestController
@RequestMapping("/dingTalk")
public class DingTalkController {

	@Autowired
	IDEnumerateService iDEnumerateService;
	
	/**
	 * 
	  *发送信息到钉钉群
	 * 
	 * @return
	 */
	@RequestMapping(value = "/satellite_id/send",method = {RequestMethod.GET,RequestMethod.POST})
    public Response send(@RequestParam(required = true) Integer satelliteId,
    		@RequestParam(required = true) String title,
    		@RequestParam(required = true) String content,
    		@RequestParam(required = true) Integer type,
    		@RequestParam boolean isAtAll,
    		@RequestParam boolean isAddTitleAndTime,
    		@RequestParam List<String> mobileList) {
		if(ObjectUtil.isEmpty(satelliteId)
				|| StringUtils.isEmpty(title)
				|| StringUtils.isEmpty(content)
				|| null == DingTalkLogEnum.getEntityByCode(type)) {
			ResponseUtil.errorResponse(ErrorResponseEnum.ERROR_90003);
		}
//		boolean ret = RobotHelperUtil.sendMessageByMarkdown(satelliteId, DingTalkLogEnum.getEntityByCode(type), title, content, mobileList, isAtAll, isAddTitleAndTime);
//		if(!ret) {
//			ResponseUtil.errorResponse(ErrorEnum.ERROR_400);
//		}
		return ResponseUtil.successResponse();
	}
}
