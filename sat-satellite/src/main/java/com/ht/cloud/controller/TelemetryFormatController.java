package com.ht.cloud.controller;


import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.RegexBO;
import com.ht.cloud.bo.TelemetryFormatBO;
import com.ht.cloud.entity.BTelemetryFormat;
import com.ht.cloud.service.IBTelemetryFormatService;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("telemetryFormat")
@RefreshScope
public class TelemetryFormatController {
    @Autowired
    private IBTelemetryFormatService ibTelemetryFormatService;

    /**
     * 新增或修改遥测处理规则
     * @param telemetryFormatBO
     * @return
     */
    @RequestMapping(value = "/saveOrUpdateTelemetry", method = {RequestMethod.POST})
    public CommonResponse<String> saveOrUpdateTelemetry(@RequestBody TelemetryFormatBO telemetryFormatBO) {

        //接收数据，处理frame_regex 和package_regex
        // 按照offset进行排序
        List<RegexBO> FrameRegexBOS = telemetryFormatBO.getFrameRegexBOS();
        List<RegexBO> packgeFormatBOs = telemetryFormatBO.getPackgeFormatBOs();
        Collections.sort(packgeFormatBOs);
        Collections.sort(FrameRegexBOS);
        BTelemetryFormat bTelemetryFormat = new BTelemetryFormat();

        //帧解析与分包规则
        //处理 frameRegex
        StringBuilder stringBuilder1 = new StringBuilder();
        FrameRegexBOS.forEach(frameRegexBO -> {
            StringBuilder stringBuilder = new StringBuilder();
            Integer bitLength = frameRegexBO.getLength();
            String fixedValue = frameRegexBO.getFixedValue();
            if (StrUtil.isNotBlank(fixedValue) && null != bitLength) {
                stringBuilder.append("(").append(fixedValue).append(")");
            } else if (StrUtil.isBlank(fixedValue) && null != bitLength) {
                stringBuilder.append("(.{").append(bitLength).append("})");
            } else {
                stringBuilder.append("(.*)");
            }
            stringBuilder1.append(stringBuilder);
            bTelemetryFormat.setFrameRegex(stringBuilder1.toString());
        });

        //处理 packageRegex
        StringBuilder stringBuilder2 = new StringBuilder();
        packgeFormatBOs.forEach(packgeFormatBO -> {
            StringBuilder stringBuilder = new StringBuilder();
            Integer bitLength = packgeFormatBO.getLength();
            String fixedValue = packgeFormatBO.getFixedValue();
            if (StrUtil.isNotBlank(fixedValue) && null != bitLength) {
                stringBuilder.append("(").append(fixedValue).append(")");
            } else if (StrUtil.isBlank(fixedValue) && null != bitLength) {
                stringBuilder.append("(.{").append(bitLength).append("})");
            } else {
                stringBuilder.append("(.*)");
            }
            stringBuilder2.append(stringBuilder);
            bTelemetryFormat.setPackageRegex(stringBuilder2.toString());
        });
        bTelemetryFormat.setPackageConfig(telemetryFormatBO.getPackageConfig());
        bTelemetryFormat.setFrameConfig(telemetryFormatBO.getFrameConfig());
        bTelemetryFormat.setFrameType(telemetryFormatBO.getFrameType());
        bTelemetryFormat.setSatelliteId(telemetryFormatBO.getSatelliteId());

        //入库
        ibTelemetryFormatService.saveOrUpdate(bTelemetryFormat);
        return CommonResponse.success("新增遥测协议成功");
    }

    /**
     * 查询遥测协议
     * @return
     */
    @RequestMapping(value = "queryTelemetry", method = {RequestMethod.POST})
    public CommonResponse<List<BTelemetryFormat>> queryTelemetry() {
        List<BTelemetryFormat> satellites = ibTelemetryFormatService.lambdaQuery().orderByAsc(BTelemetryFormat::getSatelliteId).list();
        return CommonResponse.success(satellites);
    }

    /**
     * 删除遥测协议
     * @param id
     * @return
     */
    @RequestMapping(value = "/deleteTelemetry", method = {RequestMethod.POST})
    public CommonResponse<String> deleteTelemetry(Long id) {
        ibTelemetryFormatService.lambdaUpdate().eq(BTelemetryFormat::getId, id).remove();
        return CommonResponse.success("删除成功");
    }
}
