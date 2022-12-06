package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.InstructionSendDataMessage;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;


/**
 * @author WangHuan
 * @date 2021年4月28日
 */
@FeignClient("sat-information")
public interface InformationFeignService {

    /**
     * 通知信息交互，发送指令
     *
     * @param data 消息体
     * @return
     */
    @PostMapping("/tcpService/sendInstruction")
    CommonResponse<Object> sendInstruction(@RequestBody InstructionSendDataMessage data);

    /**
     * 通知信息交互，断线重连
     *
     * @param data 消息体
     * @return
     */
    @PostMapping("/tcpService/reconnectServer")
    CommonResponse<Object> reconnectServer(@RequestBody InstructionDataMessage data);

}
