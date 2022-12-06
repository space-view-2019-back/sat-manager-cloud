package com.ht.cloud.controller;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.rule.QueryJudeRuleDTO;
import com.ht.cloud.dto.rule.SaveJudeRuleConfigDTO;
import com.ht.cloud.entity.BWatchRule;
import com.ht.cloud.enums.ParamJudgeTypeEnum;
import com.ht.cloud.enums.WatchTypeEnum;
import com.ht.cloud.service.IBWatchRuleService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.service.IWatchRuleTransService;
import com.ht.cloud.utils.StpUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.rule.RuleCaclExpVo;
import com.ht.cloud.vo.rule.RuleTypeVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/watchRule")
@Validated
public class WatchRuleController {

    @Autowired
    private IBWatchRuleService watchRuleService;

    @Autowired
    private IWatchRuleTransService watchRuleTransService;

    @Autowired
    private ISUserService userService;


    @RequestMapping(value = "/ruleTypeList")
    public CommonResponse<?> ruleTypeList() {
        List<RuleTypeVo> ret = new ArrayList<>();
        for (ParamJudgeTypeEnum ruleEnum : ParamJudgeTypeEnum.values()) {
            if(!ParamJudgeTypeEnum.COMBINE_CHECK.equals(ruleEnum)){
                ret.add(ruleEnum.toVo());
            }
        }
        return CommonResponse.success(ret.stream().collect(Collectors.groupingBy(RuleTypeVo::getType)));
    }

    @RequestMapping(value = "/translateExp")
    public CommonResponse<String> translateExp(String exp) {
        try{
            return CommonResponse.success(watchRuleTransService.translateExp(exp));
        }catch (Exception e){
            log.error("JSON解析错误",e);
        }
        return CommonResponse.error("JSON解析错误");
    }

    @RequestMapping(value = "/transToExp")
    public CommonResponse<String> transToExp(@Valid @RequestBody RuleCaclExpVo expVo) {
        try{
            return CommonResponse.success(watchRuleTransService.transToExp(expVo));
        }catch (Exception e){
            log.error("JSON解析错误",e);
        }
        return CommonResponse.error("JSON解析错误");
    }

    @RequestMapping(value = "/analysisExp")
    public CommonResponse<RuleCaclExpVo> analysisExp(@RequestParam String exp ,@RequestParam Long satelliteId) {
        try{
            return CommonResponse.success(watchRuleTransService.analysisExp(exp,satelliteId));
        }catch (Exception e){
            log.error(exp,e);
        }
        return CommonResponse.error("解析错误");
    }

    @RequestMapping(value = "/saveOrUpdateList")
    public CommonResponse<?> saveOrUpdateList(HttpServletRequest request, @Valid @RequestBody List<SaveJudeRuleConfigDTO> saveList) {
        try{
            return watchRuleService.saveOrUpdateList(saveList,StpUtil.getLoginIdAsLong());
        }catch (Exception e){
            log.error("JSON解析错误",e);
            return CommonResponse.error(e.getMessage());
        }
    }

    @RequestMapping(value = "/queryList")
    public CommonResponse<?> queryList(@Valid @RequestBody QueryJudeRuleDTO query) {
        return CommonResponse.success(watchRuleService.queryList(query));
    }

    @RequestMapping(value = "/remove")
    public CommonResponse<?> remove(@RequestParam List<Long> removeIds) {
        return watchRuleService.removeEty(removeIds);
    }

    @RequestMapping(value = "/showErrorInfo")
    public CommonResponse<?> showErrorInfo(@RequestParam Long errorId) {
        return watchRuleService.showErrorInfo(errorId);
    }

    @RequestMapping(value = "/getCommonInsWatchRule")
    public CommonResponse<String> getCommonInsWatchRule(@RequestParam Long satelliteId) {
        BWatchRule watchRule  = watchRuleService.lambdaQuery().eq(BWatchRule::getSatelliteId,satelliteId).eq(BWatchRule::getType, WatchTypeEnum.PROGRAM_INS_BLOCK_COM_BEFORE).last(SystemGlobalConstant.LAST_ONE).one();
        return CommonResponse.success(ObjectUtil.isEmpty(watchRule)? StrUtil.EMPTY:watchRule.getFormula());
    }

}
