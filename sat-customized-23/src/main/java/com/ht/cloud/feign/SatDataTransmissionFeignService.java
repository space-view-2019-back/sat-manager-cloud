package com.ht.cloud.feign;

import com.ht.cloud.bo.CommonResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-20
 **/

@FeignClient("sat-data-transmission")
public interface SatDataTransmissionFeignService {

    @PostMapping("/dataTransmission/handleDataTransmissionFile")
    CommonResponse<Object> handleDataTransmissionFile(@RequestParam Long satelliteId, @RequestParam Long taskId, @RequestParam String sourceFilePath, @RequestParam String outputFolderPath);

}
