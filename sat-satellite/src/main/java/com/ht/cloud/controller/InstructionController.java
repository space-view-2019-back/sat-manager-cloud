package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.utils.InstructionJudgeRulesUtils;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("instruction")
@RefreshScope
public class InstructionController {
    @Autowired
    IBInstructionRuleService ibInstructionRuleService;
    @Autowired
    IBInstructionService instructionService;
    @Autowired
    IBParamDataService paramDataService;

    //保存或修改指令判读规则
    @RequestMapping("/saveOrUpdateInstructionRule")
    public CommonResponse saveOrUpdateInstructionRule(@RequestParam("instructionRule") String instructionRuleJson) {
        BInstructionRule instructionRule = JacksonUtil.parseObject(instructionRuleJson, BInstructionRule.class);
        ibInstructionRuleService.saveOrUpdate(instructionRule);
        Long id = instructionRule.getId();
        ibInstructionRuleService.lambdaUpdate().eq(BInstructionRule::getId, id).update(instructionRule);
        return CommonResponse.success();
    }

    //删除判读规则
    @RequestMapping("/deleteInstructionRule")
    public CommonResponse deleteInstructionRule(@RequestParam("id") Long id) {
        ibInstructionRuleService.lambdaUpdate().eq(BInstructionRule::getId, id).remove();
        return CommonResponse.success("删除成功");
    }

    //查看规则内容
    @RequestMapping("/queryInstructionRule")
    public CommonResponse<List<BInstructionRule>> queryInstructionRule(@RequestParam("id") Long id) {
        List<BInstructionRule> instructionRules = ibInstructionRuleService.lambdaQuery().eq(BInstructionRule::getId, id).list();
        return CommonResponse.success(instructionRules);
    }

    //暂停,继续,取消判读进程
    // @RequestMapping("/paulseOrContinue")
    // public Boolean pauleOrContinue(@RequestParam("paulse") int paulse ){
    //     ibInstructionRuleService.paulseOrContinue(paulse);
    //     return
    // }

    //手动添加或修改指令
    @RequestMapping("/saveOrUpdateInstruction")
    public CommonResponse saveOrUpdate(@RequestBody BInstruction instruction) {
        instructionService.saveOrUpdate(instruction);
        Long id = instruction.getId();
        instructionService.lambdaUpdate().eq(BInstruction::getId, id).update(instruction);
        return CommonResponse.success();
    }

    //删除指令
    @RequestMapping("/deleteInstruction")
    public CommonResponse deleteInstruction(@RequestBody BInstruction instruction) {
        instructionService.lambdaUpdate().eq(BInstruction::getId, instruction.getId()).remove();
        return CommonResponse.success("删除成功");
    }

    //查询所有指令
    @RequestMapping("/queryInstruction")
    public CommonResponse queryInstruction(@RequestBody BInstruction instruction) {
        List<BInstruction> instructions = instructionService.lambdaQuery().eq(BInstruction::getSatelliteId, instruction.getSatelliteId()).
                eq(BInstruction::getId, instruction.getId()).orderByAsc(BInstruction::getId).list();
        return CommonResponse.success(instructions);
    }

    //更改指令可用状态
    @RequestMapping("/toggleInstructionStatus")
    public CommonResponse toggleInstructionStatus(@RequestBody BInstruction instruction){
        Boolean status = instruction.getIsDisable();
        instructionService.lambdaUpdate().set(BInstruction::getIsDisable, !status)
                .eq(BInstruction::getId, instruction.getId()).update();
        return CommonResponse.success("ok");
    }

    //手动上注指令接口
    @RequestMapping("/sendInstruction")
    public CommonResponse sendInstruction(@RequestBody BInstruction instruction) {
        BInstructionRule bInstructionRule = ibInstructionRuleService.lambdaQuery().eq(BInstructionRule::getAssociatedInstructionId, instruction.getId()).one();
        BParamData paramData = paramDataService.lambdaQuery().eq(BParamData::getParamId, bInstructionRule.getParamId()).one();
        Boolean isOk = InstructionJudgeRulesUtils.healthCheck(paramData, bInstructionRule);
        if (isOk) {
            return CommonResponse.success("指令参数正常");
        }
        toggleInstructionStatus(instruction);
        return CommonResponse.success("指令参数异常");
    }

    // 停止
    @RequestMapping(value = "testStop",method = {RequestMethod.POST})
    public void testStop(@RequestBody InstructionDataMessage msgInfo){
        ibInstructionRuleService.stopInstruction(msgInfo);  //就是这个接口  给个id
    }

    // 暂停
    @RequestMapping(value = "paulse",method = {RequestMethod.POST})
    public void paulse(@RequestBody InstructionDataMessage msgInfo){
        ibInstructionRuleService.paulse(msgInfo);
    }

//    // 暂停
    @RequestMapping(value = "goon",method = {RequestMethod.POST})
    public void goon(@RequestBody InstructionDataMessage msgInfo){
        ibInstructionRuleService.goon(msgInfo);
    }



    //  暂停/停止/继续
        @RequestMapping(value = "test11111",method = {RequestMethod.POST})
    public void test11111(@RequestBody BTelemetryPlan telemetryPlan)throws InterruptedException{
        ibInstructionRuleService.startPreJudge(telemetryPlan);
        }

    public static void main(String[] args) {
        InstructionDataMessage msgInfo = new InstructionDataMessage();
        msgInfo.setSatelliteId(1L);

        System.out.println(JacksonUtil.toJsonString(msgInfo));
    }
}
