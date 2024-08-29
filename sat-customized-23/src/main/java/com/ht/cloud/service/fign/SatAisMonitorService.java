package com.ht.cloud.service.fign;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.PushObsAisDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;


@FeignClient("sat-ais-monitor")
public interface SatAisMonitorService {

    @PostMapping("/aisData/pushByObs")
    CommonResponse<String> pushByObs(@RequestBody PushObsAisDto pushObsAisDto);

}
