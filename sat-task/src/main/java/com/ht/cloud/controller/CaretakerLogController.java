package com.ht.cloud.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.SCaretakerLog;
import com.ht.cloud.service.ISCaretakerLogService;
import com.ht.cloud.service.feign.SatAuthUserFeignService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StpUtil;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.List;


@RestController
@RequestMapping("/caretakerLog")
public class CaretakerLogController {
    @Autowired
    private SatAuthUserFeignService satAuthUserFeignService;

    @Autowired
    private ISCaretakerLogService caretakerLogService;

    /**
     * 值班日志批量保存更新
     *
     * @param data
     * @return
     */
    @RequestMapping(value = "/saveBatch", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> saveBatch(HttpServletRequest request, String data) {
        if (!StringUtils.isEmpty(data)) {
            List<SCaretakerLog> dataList = JacksonUtil.parseObject(data, new TypeReference<List<SCaretakerLog>>() {
            });
            //最低包含一条日志
            SCaretakerLog first = dataList.get(0);
            Long planId = first.getCaretakerPlanId();
            //不可修改
//	        Integer count = caretakerLogService.lambdaQuery().eq(SCaretakerLog::getCaretakerPlanId, planId).eq(SCaretakerLog::getFlag, UpdateFlagEnum.UN_UPDATE.getCode()).count();
//	        if(count > 0) {
//	        	return CommonResponse.validateError("该数据不可修改！");
//	        }
            /*  清空日志 */
//	        caretakerLogService.lambdaUpdate().eq(SCaretakerLog::getCaretakerPlanId, planId).eq(SCaretakerLog::getFlag, UpdateFlagEnum.UPDATE.getCode()).remove();
            /* 插入新的日志 */
            Iterator<SCaretakerLog> logIterator = dataList.iterator();
            while (logIterator.hasNext()) {
                SCaretakerLog item = logIterator.next();
                if (StringUtils.isEmpty(item.getLogType())) {
                    logIterator.remove();
                } else {
                    //需要获取当前插入数据的用户
                    item.setInsertUserId(satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId());
                    item.setUpdateTime(LocalDateTime.now());
                    item.setInsertTime(LocalDateTime.now());
                }
            }
            caretakerLogService.saveBatch(dataList);
        }
        return CommonResponse.success();
    }

    /**
     * 根据值班计划ID，获取对应的值班日志
     *
     * @param caretakerPlanId
     * @return
     */
    @RequestMapping(value = "/list", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<List<SCaretakerLog>> list(@RequestParam String caretakerPlanId) {
        List<SCaretakerLog> dataList = caretakerLogService.lambdaQuery().eq(SCaretakerLog::getCaretakerPlanId, caretakerPlanId).orderByDesc(SCaretakerLog::getInsertTime).list();
        return CommonResponse.success(dataList);
    }

}
