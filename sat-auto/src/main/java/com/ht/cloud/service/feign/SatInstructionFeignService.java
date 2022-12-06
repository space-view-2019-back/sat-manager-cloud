package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;


/**
 * @author WangHuan
 * @date 2021年5月13日
 */
@FeignClient("sat-instruction")
public interface SatInstructionFeignService {

    /**
     * 根据卫星ID暂停队列
     *
     * @param satelliteId 卫星id
     */
    @PostMapping(value = "instructionQueue/suspendBySatellite")
    CommonResponse<String> suspendBySatellite(@RequestParam("satelliteId") Long satelliteId);


    /**
     * 根据故障ID初始化故障队列
     * @param errorId 故障ID
     */
    @PostMapping(value = "instructionQueue/initErrorQueue")
    CommonResponse<?> instructionQueue(@RequestParam("errorId") Long errorId);


}
