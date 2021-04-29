package com.ht.cloud.service.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;


/**
 * 
 * @author WangHuan
 * @date 2021年4月28日
 */
@FeignClient("sat-information")
public interface InformationFeignService {
	
    @PostMapping("/tcpService/sendInstruction")
    CommonResponse<Object> sendInstruction(@RequestBody InstructionDataMessage data);
}
