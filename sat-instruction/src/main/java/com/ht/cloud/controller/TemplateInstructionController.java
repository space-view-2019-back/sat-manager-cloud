package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.RTemplateInstruction;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IRTemplateInstructionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/templateInstruction")
public class TemplateInstructionController {
    @Autowired
    IRTemplateInstructionService templateInstructionService;
    @Autowired
    IBInstructionService instructionService;

    /**
     * 保存或修改模板指令
     *
     * @param templateInstruction
     * @return
     */
    @RequestMapping("/saveTemInstruction")
    public CommonResponse saveTemInstruction(RTemplateInstruction templateInstruction) {
        BInstruction instruction = instructionService.lambdaQuery().eq(BInstruction::getId, templateInstruction.getInstructionId()).one();
        if (null != instruction) {
            templateInstruction.setInstructionOption("{"+templateInstruction.getInstructionOption()+"}");
            templateInstructionService.saveOrUpdate(templateInstruction);
        }
        return CommonResponse.success();
    }

    /**
     * 删除模板指令
     *
     * @param id
     * @return
     */
    @RequestMapping("/deleteTemInstruction")
    public CommonResponse deleteTemInstruction(Long id) {
        templateInstructionService.lambdaUpdate().eq(RTemplateInstruction::getId, id).remove();
        return CommonResponse.success();
    }

    /**
     * 查询指令
     *
     * @return
     */
    @RequestMapping("/queryAllTemInstruction")
    public CommonResponse<Map<String, List<RTemplateInstruction>>> queryAllTemInstruction() {
        List<RTemplateInstruction> temInstructions = templateInstructionService.list();
        Map<String, List<RTemplateInstruction>> map = new HashMap<>();
        temInstructions.stream().collect(Collectors.groupingBy(RTemplateInstruction::getSatelliteId))
                .forEach((satId, ins) -> {
                    map.put(String.valueOf(satId), ins);
                });
        return CommonResponse.success(map);
    }
}
