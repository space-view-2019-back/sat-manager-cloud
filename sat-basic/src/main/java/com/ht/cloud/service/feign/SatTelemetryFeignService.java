package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Description:
 *
 * @author wh
 * @date 2021年07月28日
 */
@FeignClient("sat-telemetry")
public interface SatTelemetryFeignService {

    @PostMapping("/telemetryFrame/playBackObsDat")
    CommonResponse<?> playBackObsDat(@RequestBody FramePlayBackConfig config);

}
