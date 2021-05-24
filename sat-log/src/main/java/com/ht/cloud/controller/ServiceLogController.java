package com.ht.cloud.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.IServiceLogService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.ServiceLogVo;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/serviceLog")
public class ServiceLogController {

    @Resource
    private IServiceLogService serviceLogService;

    @RequestMapping(value = "/list",method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Object> list(String condition,String page) {
        Page<SServiceLog> pageInfo = JacksonUtil.parseObject(page, Page.class);
        LambdaQueryWrapper<SServiceLog> queryWrapper = Wrappers.lambdaQuery();
        if(StringUtils.isNotEmpty(condition)) {
            ServiceLogVo query =  JacksonUtil.parseObject(condition, ServiceLogVo.class);
            ServiceLogTypeEnum enums = null;
            //判断师傅需要必填code
            try {
                enums = ServiceLogTypeEnum.getEtyByType(query.getType());
            }catch (Exception e) {
                return CommonResponse.validateError("type不能为空!");
            }
            //这种类型需要关联其他表来查询，必填code
            if(enums.isNeedId()
                    && StringUtils.isEmpty(query.getCode())) {
                return CommonResponse.validateError("code不能为空!");
            }
            //默认查一天
            if(ObjectUtils.isEmpty(query.getStartTime())) {
                query.setEndTime(LocalDateTime.now());
                query.setStartTime(query.getEndTime().minusDays(1));
            }
            //#### 还需要关联表取查询
            queryWrapper.eq(ObjectUtils.isNotEmpty(query.getType()), SServiceLog::getType,query.getType())
                    .between(SServiceLog::getInsertTime, query.getStartTime(), query.getEndTime());
            queryWrapper.orderByDesc(SServiceLog::getId);
            IPage<SServiceLog> queryList = serviceLogService.listWithDetailPaging(pageInfo, queryWrapper);
            return  CommonResponse.success(queryList);
        }
        return CommonResponse.validateError("必须含有查询条件！");
    }

    /**
     * 查询日志内容
     *
     * @param serviceLog 查询条件
     * @return 查询日志内容
     */
    @RequestMapping("/queryLog")
    public CommonResponse<List<SServiceLogBO>> queryLog(@RequestBody SServiceLogBO serviceLog) {
        List<SServiceLogBO> logList = serviceLogService.queryLog(serviceLog);
        return CommonResponse.success(logList);
    }
}
