package com.ht.cloud.service.feign;

import java.util.Map;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.ht.cloud.bo.CommonResponse;


/**
 * 
 * @author WangHuan
 * @date 2021年5月13日
 */
@FeignClient("sat-instruction")
public interface SatInstructionFeignService {
	
	/**
     * 根据卫星ID包装指令内容
     * @param satelliteId 卫星id
     * @param content 待包装的指令内容
     * @param insType 指令类型
     * @return 包装好的指令内容
     */
    @PostMapping(value = "instruction/generateInstruction")
    public CommonResponse<String> generateInstruction(@RequestParam("satelliteId") Long satelliteId,@RequestParam("content") String content,@RequestParam("insType") Integer insType);
	
    

    /**
     * 根据 指令模板包装 生成指令块
     * @param satelliteId 卫星id
     * @param templateId 指令模板ID
     * @param configMap  模板配置
     * @param startTime	 任务开始时间
     * @param endTime	任务结束时间
     * @return 指令块
     */
    @PostMapping(value = "instruction/generateInstructionBlock")
    public CommonResponse<String> generateInstructionBlock(@RequestBody Map<String,Object> paramMap);
    
}
