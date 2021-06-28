package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.SServiceLogType;
import com.ht.cloud.service.ISServiceLogTypeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/serviceLogType")
public class ServiceLogTypeController {

    @Autowired
    ISServiceLogTypeService serviceLogTypeService;

    /**
     * 新增或修改日志类型数据
     *
     * @param logType
     * @return
     */
    @RequestMapping("/saveOrUpdateLogType")
    public CommonResponse saveOrUpdateLogType(SServiceLogType logType) {
        serviceLogTypeService.saveOrUpdate(logType);
        return CommonResponse.success();
    }

    /**
     * 查询所有日志类型
     *
     * @return
     */
    @RequestMapping("/queryAllLogType")
    public CommonResponse<List<SServiceLogType>> queryAllLogType() {
        List<SServiceLogType> logTypeList = serviceLogTypeService.lambdaQuery().orderByAsc(SServiceLogType::getType).list();
        return CommonResponse.success(logTypeList);
    }

    /**
     * 删除日志类型
     *
     * @param id
     * @return
     */
    @RequestMapping("/deleteLogType")
    public CommonResponse deleteLogType(Long id) {
        serviceLogTypeService.lambdaUpdate().eq(SServiceLogType::getId, id).remove();
        return CommonResponse.success();
    }
}
