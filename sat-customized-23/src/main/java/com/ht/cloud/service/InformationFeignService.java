package com.ht.cloud.service;

import com.ht.cloud.bo.CommonResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * @program: sat-manager-cloud
 * @description: 信息交互微服务接口远程调用
 * @author: JiachengLai
 * @create: 2021-04-19
 **/
@FeignClient("sat-information")
public interface InformationFeignService {

    @PostMapping(value = "/dataTransmission/end/notify")
    CommonResponse<Object> notifyDataTransmissionTaskEnd(@RequestParam("dataTransmissionId") Long dataTransmissionId);
}
