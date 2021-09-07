package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;


/**
 * @author WangHuan
 * @date 2021年5月13日
 */
@FeignClient("sat-instruction")
public interface SatInstructionFeignService {

    /**
     * 根据卫星ID包装指令内容
     *
     * @param satelliteId 卫星id
     * @param content     待包装的指令内容
     * @param insType     指令类型
     * @return 包装好的指令内容
     */
    @PostMapping(value = "instruction/generateInstruction")
    CommonResponse<String> generateInstruction(@RequestParam("satelliteId") Long satelliteId, @RequestParam("content") String content, @RequestParam("insType") Integer insType);

    /**
     * 根据 指令模板包装 生成指令块
     *
     * @param satelliteId 卫星id
     * @param templateId  指令模板ID
     * @param configMap   模板配置
     * @param startTime   任务开始时间
     * @param endTime     任务结束时间
     * @return 指令块
     */
    @PostMapping(value = "instruction/generateInstructionBlock")
    CommonResponse<String> generateInstructionBlock(@RequestBody Map<String, Object> paramMap);

    /**
     * 根据指令模板生成模板指令
     *
     * @param satelliteId             卫星id
     * @param templateId              指令模板id
     * @param startTime               任务开始时间
     * @param endTime                 任务结束时间
     * @param idSelectedOptionMapJson key-b_instruction_block_category_detail或b_data_block_type_detail表id value-用户的选项或输入值
     */
    @PostMapping(value = "instructionTemplate/generateTemplateInstruction")
    CommonResponse<Object> generateTemplateInstruction(@RequestParam("satelliteId") Long satelliteId, @RequestParam("templateId") Long templateId, @RequestParam("startTime") String startTime, @RequestParam("endTime") String endTime, @RequestParam("idSelectedOptionMap") String idSelectedOptionMapJson);

    /**
     * 根据卫星ID获取指令模板及模板详情
     *
     * @param satelliteId  卫星id
     * @param templateType 任务指令模板类型，详见TemplateTypeEnum
     */
    @PostMapping(value = "instructionTemplate/getInstructionTemplateDetails")
    CommonResponse<Object> getInstructionTemplateDetails(@RequestParam("satelliteId") Long satelliteId, @RequestParam("templateType") Integer templateType);
}
