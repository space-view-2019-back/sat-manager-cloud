package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.rule.QueryJudeRuleDTO;
import com.ht.cloud.model.dto.rule.SaveJudeRuleConfigDTO;
import com.ht.cloud.model.enums.ParamJudgeTypeEnum;
import com.ht.cloud.model.vo.rule.RuleCaclExpVo;
import com.ht.cloud.model.vo.rule.RuleTypeVo;
import com.ht.cloud.service.IBWatchRuleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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

    @SaCheckPermission(value = {"interpretationManagement:display", "healthMonitor:display"})
    @RequestMapping(value = "/ruleTypeList")
    public CommonResponse<?> ruleTypeList() {
        List<RuleTypeVo> ret = new ArrayList<>();
        for (ParamJudgeTypeEnum ruleEnum : ParamJudgeTypeEnum.values()) {
            ret.add(ruleEnum.toVo());
        }
        return CommonResponse.success(ret.stream().collect(Collectors.groupingBy(RuleTypeVo::getType)));
    }

    @SaCheckPermission(value = "interpretationManagement:display")
    @RequestMapping(value = "/translateExp")
    public CommonResponse<String> translateExp(String exp) {
        try {
            return CommonResponse.success(watchRuleService.translateExp(exp));
        } catch (Exception e) {
            log.error("JSON解析错误", e);
        }
        return CommonResponse.error("JSON解析错误");
    }

    @SaCheckPermission(value = "interpretationManagement:display")
    @RequestMapping(value = "/transToExp")
    public CommonResponse<String> transToExp(@Valid @RequestBody RuleCaclExpVo expVo) {
        try {
            return CommonResponse.success(watchRuleService.transToExp(expVo));
        } catch (Exception e) {
            log.error("JSON解析错误", e);
        }
        return CommonResponse.error("JSON解析错误");
    }

    @SaCheckPermission(value = "interpretationManagement:display")
    @RequestMapping(value = "/analysisExp")
    public CommonResponse<RuleCaclExpVo> analysisExp(@RequestParam String exp, @RequestParam Long satelliteId) {
        try {
            return CommonResponse.success(watchRuleService.analysisExp(exp, satelliteId));
        } catch (Exception e) {
            log.error(exp, e);
        }
        return CommonResponse.error("解析错误");
    }

    @SaCheckPermission(value = "interpretationManagement:display")
    @RequestMapping(value = "/saveOrUpdateList")
    public CommonResponse<?> saveOrUpdateList(HttpServletRequest request, @Valid @RequestBody List<SaveJudeRuleConfigDTO> saveList) {
        try {
            return watchRuleService.saveOrUpdateList(saveList, StpUtil.getLoginIdAsLong());
        } catch (Exception e) {
            log.error("JSON解析错误", e);
            return CommonResponse.error(e.getMessage());
        }
    }

    @SaCheckPermission(value = "interpretationManagement:display")
    @RequestMapping(value = "/queryList")
    public CommonResponse<?> queryList(@Valid @RequestBody QueryJudeRuleDTO query) {
        return CommonResponse.success(watchRuleService.queryList(query));
    }

    @SaCheckPermission(value = "interpretationManagement:display")
    @RequestMapping(value = "/remove")
    public CommonResponse<?> remove(@RequestParam List<Long> removeIds) {
        return watchRuleService.removeEty(removeIds);
    }

    @SaCheckPermission(value = "interpretationManagement:display")
    @RequestMapping(value = "/showErrorInfo")
    public CommonResponse<?> showErrorInfo(@RequestParam Long errorId) {
        return watchRuleService.showErrorInfo(errorId);
    }

}
