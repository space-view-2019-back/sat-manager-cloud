package com.ht.cloud.service.feign;

import com.ht.cloud.bo.FramePlayBackConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * @program: sat-manager-cloud
 * @description: SatTelemetry接口远程调用
 * @author: JiachengLai
 * @create: 2022-04-12
 **/
@FeignClient("sat-telemetry")
public interface SatTelemetryFeignService {

    /**
     * 回放OBS上的遥测数据
     *
     * @param config 遥测回放配置
     */
    @PostMapping("/telemetryFrame/playBackObsDat")
    void playBackObsDat(@RequestBody FramePlayBackConfig config);
    
    /**
     * 回放指定文件路径的遥测数据
     *
     * @param config 遥测回放配置
     */
    @PostMapping("/telemetryFrame/playBackByDat")
    void playBackByDat(@RequestBody FramePlayBackConfig config);

}
