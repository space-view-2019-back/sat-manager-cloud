package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.watch.ResetWatchRule;
import com.ht.cloud.model.dto.InstructionApplyInfoDTO;
import com.ht.cloud.model.dto.ins.UpdateInsUseStatusDTO;
import com.ht.cloud.model.dto.rule.*;
import com.ht.cloud.model.dto.watch.QueryApplyCenterWatchDTO;
import com.ht.cloud.model.entity.BError;
import com.ht.cloud.model.entity.BWatchApplyCache;
import com.ht.cloud.model.entity.BWatchRule;
import com.ht.cloud.model.entity.SWatchRuleLog;
import com.ht.cloud.model.enums.ApplyStatus;
import com.ht.cloud.model.enums.OperateType;
import com.ht.cloud.model.enums.ParamJudgeTypeEnum;
import com.ht.cloud.model.enums.WatchDataType;
import com.ht.cloud.model.vo.rule.RuleCalcExpVo;
import com.ht.cloud.model.vo.rule.RuleTypeVo;
import com.ht.cloud.service.IBErrorService;
import com.ht.cloud.service.IBWatchApplyCacheService;
import com.ht.cloud.service.IBWatchRuleService;
import com.ht.cloud.service.ISWatchRuleLogService;
import com.ht.cloud.service.feign.SatTelemetryConsumerFeignService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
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
    private IBWatchApplyCacheService watchApplyCacheService;

    @Autowired
    private IBErrorService errorService;

    @Autowired
    private ISWatchRuleLogService watchRuleLogService;

    @Autowired
    private SatTelemetryConsumerFeignService satTelemetryConsumerFeignService;

    @SaCheckPermission(value = {"faultManagement:display", "healthMonitor:display"})
    @GetMapping(value = "/ruleTypeList")
    public CommonResponse<?> ruleTypeList() {
        List<RuleTypeVo> ret = new ArrayList<>();
        for (ParamJudgeTypeEnum ruleEnum : ParamJudgeTypeEnum.values()) {
            ret.add(ruleEnum.toVo());
        }
        return CommonResponse.success(ret.stream().collect(Collectors.groupingBy(RuleTypeVo::getType)));
    }

    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/transToChineseExp")
    public CommonResponse<String> transToChineseExp(@Valid @RequestBody RuleCalcExpVo expDto) {
        try {
            return CommonResponse.success(watchRuleService.transToChineseExp(expDto));
        } catch (Exception e) {
            CommonResponse.error("JSON解析错误");
        }
        return CommonResponse.error("JSON解析错误");
    }

    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/transToExp")
    public CommonResponse<String> transToExp(@Valid @RequestBody RuleCalcExpVo expVo) {
        try {
            return CommonResponse.success(watchRuleService.transToExp(expVo));
        } catch (Exception e) {
            log.error("JSON解析错误", e);
        }
        return CommonResponse.error("JSON解析错误");
    }

    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/analysisExp")
    public CommonResponse<RuleCalcExpVo> analysisExp(@Valid @RequestBody TransExpDto expDto) {
        try {
            return CommonResponse.success(watchRuleService.analysisExp(expDto.getExp(), expDto.getSatelliteId()));
        } catch (Exception e) {
            log.error("解析错误" + JacksonUtil.toJsonString(expDto), e);
        }
        return CommonResponse.error("解析错误");
    }


    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/saveOrUpdateList")
    public CommonResponse<?> saveOrUpdateList(@Valid @RequestBody List<SaveWatchRuleConfigDTO> configDTOList) {
        try {
            return watchRuleService.saveOrUpdateConfig(configDTOList, StpUtil.getLoginIdAsLong());
        } catch (Exception e) {
            log.error("JSON解析错误", e);
            return CommonResponse.error(e.getMessage());
        }
    }

    @PostMapping("/operateRule")
    @SaCheckPermission(value = "faultManagement:approveRule")
    public CommonResponse<?> operateIns(@Valid @RequestBody OperateRuleDTO dataDto) {
        Long curUserId = StpUtil.getLoginIdAsLong();
        dataDto.setLoginId(curUserId);
        List<BWatchApplyCache> dataList = watchRuleService.getOperateList(dataDto);
        if (CollectionUtil.isEmpty(dataList)
                || dataList.size() != dataDto.getVersionIdList().size()) {
            return CommonResponse.error("不存在可以操作的指令！请重新选择");
        }
        LocalDateTime now = LocalDateTime.now();
        // 批量状态设置
        setUserOperateInfo(dataList, dataDto.getSuccess(), curUserId, now, dataDto.getDescription());
        List<BWatchApplyCache> batchUpdateInsList = new ArrayList<>();
        List<SWatchRuleLog> addLogList = new ArrayList<>();
        dataList.forEach(rule -> {
            normalOperate(rule.getApplyStatus(), curUserId, now, rule, batchUpdateInsList, addLogList);
        });
        List<BWatchApplyCache> applyFinishList = dataList.stream().filter(item -> ApplyStatus.APPLY_SUCCESS.equals(item.getApplyStatus())).collect(Collectors.toList());
        if (CollectionUtil.isNotEmpty(batchUpdateInsList)) {
            watchRuleService.updateBatchApply(batchUpdateInsList);
        }
        if (CollectionUtil.isNotEmpty(applyFinishList)) {
            applySuccess(applyFinishList);
        }
        addLogList.forEach(item -> {
            item.setDescription(dataDto.getDescription());
        });
        watchRuleLogService.saveBatch(addLogList);
        return CommonResponse.success();
    }

    private void normalOperate(ApplyStatus applyStatus, Long curUserId, LocalDateTime now, BWatchApplyCache watchRule, List<BWatchApplyCache> batchUpdateInsList, List<SWatchRuleLog> addLogList) {
        watchRule.setApplyInfo(JacksonUtil.toJsonString(watchRule.getApplyList()));
        watchRule.setVerifyInfo(JacksonUtil.toJsonString(watchRule.getVerifyList()));
        batchUpdateInsList.add(watchRule);
        SWatchRuleLog addLog = watchRule.newLog(now, curUserId);
        addLogList.add(addLog);
        addLog.setOperateType(applyStatus.getOperateType());
        log.info("{}...{} ", applyStatus.getDesc(), watchRule.getVersionId());
    }

    private void setUserOperateInfo(List<BWatchApplyCache> dataList, Boolean success, Long curUserId, LocalDateTime now, String desc) {
        dataList.forEach(data -> {
            data.initApplyInfo();
            if (ApplyStatus.APPLY.equals(data.getApplyStatus())) {
                data.setApplyStatus(success ? ApplyStatus.APPLY_SUCCESS : ApplyStatus.APPLY_FAIL);
                changeApplyStatus(data.getApplyList(), curUserId, data.getApplyStatus(), now, desc);
            } else {
                data.setApplyStatus(success ? ApplyStatus.APPLY : ApplyStatus.VERIFY_FAIL);
                changeApplyStatus(data.getVerifyList(), curUserId, data.getApplyStatus(), now, desc);
            }
            data.setApplyInfo(JacksonUtil.toJsonString(data.getApplyList()));
            data.setVerifyInfo(JacksonUtil.toJsonString(data.getVerifyList()));
            data.setUpdateTime(now);
        });

    }

    public void changeApplyStatus(List<InstructionApplyInfoDTO> applyInfoDTOList, Long userId, ApplyStatus status
            , LocalDateTime now, String desc) {
        applyInfoDTOList.stream().filter(item -> item.getUserId().equals(userId)).forEach(item -> {
            item.setStatus(status);
            item.setApplyTime(now);
            item.setDesc(desc);
        });
    }


    /**
     * @param applyFinishList 目前不需要批量，所有只有一个
     */
    public void applySuccess(List<BWatchApplyCache> applyFinishList) {
        List<BWatchApplyCache> removeList = applyFinishList.stream().filter(item -> OperateType.DELETE.equals(item.getOperateType())).collect(Collectors.toList());
        List<BWatchApplyCache> disableList = applyFinishList.stream().filter(item -> OperateType.DISABLE.equals(item.getOperateType())).collect(Collectors.toList());
        List<BWatchApplyCache> enableList = applyFinishList.stream().filter(item -> OperateType.ENABLE.equals(item.getOperateType())).collect(Collectors.toList());

        List<Long> ruleId = applyFinishList.stream().filter(item -> WatchDataType.PARAM.equals(item.getDataType())).map(item -> item.getRuleId()).collect(Collectors.toList());

        /* 删除 */
        if (CollectionUtil.isNotEmpty(removeList)) {
            watchRuleService.lambdaUpdate()
                    .in(BWatchRule::getVersionId, disableList.stream().map(item -> item.getVersionId()).collect(Collectors.toList()))
                    .remove();
        }
        if (CollectionUtil.isNotEmpty(disableList)) {
            watchRuleService.lambdaUpdate()
                    .set(BWatchRule::isDisable, Boolean.TRUE)
                    .in(BWatchRule::getVersionId, disableList.stream().map(item -> item.getVersionId()).collect(Collectors.toList()))
                    .update();
        }
        if (CollectionUtil.isNotEmpty(enableList)) {
            watchRuleService.lambdaUpdate()
                    .set(BWatchRule::isDisable, Boolean.FALSE)
                    .in(BWatchRule::getVersionId, enableList.stream().map(item -> item.getVersionId()).collect(Collectors.toList()))
                    .update();
        }
        if (CollectionUtil.isNotEmpty(ruleId)) {
            try {
                satTelemetryConsumerFeignService.resetCache(new ResetWatchRule(ruleId));
            } catch (Exception e) {
                log.error("satTelemetryConsumer 调用失败", e);
            }
        }
    }

    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/queryList")
    public CommonResponse<?> queryList(@Valid @RequestBody QueryJudeRuleDTO query) {
        query.setQueryInfo(StrUtil.queryAllFmt(query.getQueryInfo()));
        return CommonResponse.success(watchRuleService.queryList(query));
    }

    @Operation(summary = "待处理数目查询")
    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/unHandleCount")
    public CommonResponse<?> unHandleCount(@Valid @RequestBody QueryJudeRuleDTO query) {
        String loginId = StpUtil.getLoginIdAsString();
        return CommonResponse.success(watchRuleService.unHandleCount(loginId));
    }

    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/remove")
    public CommonResponse<?> remove(@RequestParam Long versionId) {
        BWatchApplyCache data = watchApplyCacheService.getEditData(versionId);
        if (ObjectUtil.isNull(data)) {
            return CommonResponse.error("存在不可删除的指令，请检查");
        }

        /*  批量删除指令申请 */
        Long curUserId = StpUtil.getLoginIdAsLong();
        LocalDateTime now = LocalDateTime.now();
        data.resetApplyInfo();
        data.setOperateType(OperateType.DELETE);
        data.setApplyStatus(ApplyStatus.VERIFY);
        data.resetVersion(now);
        data.setCommitUserId(curUserId);
        SWatchRuleLog log = data.newLog(now, curUserId);
        log.setDescription("删除申请");
        log.setDataType(data.getDataType());
        log.setOperateType(OperateType.DELETE);

        if (WatchDataType.ERROR.equals(data.getDataType())) {
            BError bError = errorService.lambdaQuery().in(BError::getId, data.getRuleId()).one();
            log.setDataInfo(bError.transLogData());
        }
        watchRuleService.resetVersion(data.getRuleId(), data.getVersionId());
        watchApplyCacheService.save(data);
        watchRuleLogService.save(log);
        return CommonResponse.success();
    }

    @PostMapping("/changeStatus")
    @SaCheckPermission(value = "faultManagement:display")
    public CommonResponse<?> changeStatus(@RequestBody UpdateInsUseStatusDTO useStatusDTO) {
        OperateType operateType = useStatusDTO.isEnable() ? OperateType.ENABLE : OperateType.DISABLE;
        BWatchApplyCache data = watchApplyCacheService.getEditData(useStatusDTO.getDataId());
        if (ObjectUtil.isNull(data)) {
            return CommonResponse.error("不可修改状态，请检查");
        }

        /*  批量删除指令申请 */
        Long curUserId = StpUtil.getLoginIdAsLong();
        LocalDateTime now = LocalDateTime.now();

        data.resetApplyInfo();
        data.setOperateType(operateType);
        data.setApplyStatus(ApplyStatus.VERIFY);
        data.resetVersion(now);

        SWatchRuleLog log = data.newLog(now, curUserId);
        log.setDescription(operateType.getDesc() + "-申请");
        log.setOperateType(operateType);
        data.setCommitUserId(curUserId);

        watchApplyCacheService.save(data);
        watchRuleService.resetVersion(data.getRuleId(), data.getVersionId());
        watchRuleLogService.save(log);
        return CommonResponse.success();
    }


    @SaCheckPermission(value = "faultManagement:display")
    @GetMapping(value = "/showErrorInfo")
    public CommonResponse<?> showErrorInfo(@RequestParam Long errorId) {
        return watchRuleService.showErrorInfo(errorId);
    }

    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/cancelApply")
    public CommonResponse<?> cancelApply(@RequestParam Long versionId) {
        Long curUserId = StpUtil.getLoginIdAsLong();
        BWatchApplyCache watchApplyCache = watchApplyCacheService.lambdaQuery().eq(BWatchApplyCache::getVersionId, versionId)
                .in(BWatchApplyCache::getApplyStatus, Arrays.asList(ApplyStatus.VERIFY, ApplyStatus.APPLY))
                .one();
        if (ObjectUtil.isNull(watchApplyCache)
                || !watchApplyCache.getCommitUserId().equals(curUserId)) {
            return CommonResponse.error("不支持撤销");
        }
        OperateType operateType = OperateType.CANCEL;
        SWatchRuleLog log = watchApplyCache.newLog(LocalDateTime.now(), curUserId);
        log.setDescription(operateType.getDesc() + "-申请");
        log.setOperateType(operateType);

        watchApplyCache.setOperateType(operateType);
        watchApplyCache.setApplyStatus(ApplyStatus.CANCEL);

        watchApplyCacheService.updateById(watchApplyCache);
        watchRuleLogService.save(log);
        return CommonResponse.success();
    }

    @PostMapping("/applyCenter")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> applyCenter(@Valid @RequestBody QueryApplyCenterWatchDTO query) {
        Long loginId = StpUtil.getLoginIdAsLong();
        query.setLoginId(loginId);
        return CommonResponse.success(watchApplyCacheService.applyCenter(query));
    }


    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/applyTransfer")
    public CommonResponse<?> applyTransfer(@Valid @RequestBody RuleApplyTransmitDTO transmitDTO) {
        Long curUserId = StpUtil.getLoginIdAsLong();
        if (ObjectUtil.equals(transmitDTO.getTransmitUserId(), curUserId)) {
            return CommonResponse.error("转交人不能是本人");
        }
        BWatchApplyCache watchApplyCache = watchApplyCacheService.lambdaQuery().eq(BWatchApplyCache::getVersionId, transmitDTO.getVersionId())
                .in(BWatchApplyCache::getApplyStatus, Arrays.asList(ApplyStatus.VERIFY, ApplyStatus.APPLY))
                .one();

        if (ObjectUtil.isNull(watchApplyCache)) {
            return CommonResponse.error("不支持转交");
        }
        watchApplyCache.initApplyInfo();
        OperateType operateType = OperateType.TRANSMIT;

        if (ApplyStatus.VERIFY.equals(watchApplyCache.getApplyStatus())) {
            if (!watchApplyCache.getVerifyInfo().contains(curUserId.toString())) {
                return CommonResponse.error("【校验】无权限转交");
            }
            changeUser(watchApplyCache.getVerifyList(), curUserId, transmitDTO.getTransmitUserId());
        } else {
            if (!watchApplyCache.getApplyInfo().contains(curUserId.toString())) {
                return CommonResponse.error("【审批】无权限转交");
            }
            changeUser(watchApplyCache.getApplyList(), curUserId, transmitDTO.getTransmitUserId());
        }
        SWatchRuleLog log = watchApplyCache.newLog(LocalDateTime.now(), curUserId);
        log.setDescription(operateType.getDesc());
        log.setOperateType(operateType);
        log.setDescription(transmitDTO.getDescription());
        log.setTransmitUserId(transmitDTO.getTransmitUserId());
        watchApplyCache.setOperateType(operateType);
        watchApplyCache.applyInfoToJson();
        watchApplyCache.setUpdateTime(log.getCreateTime());
        watchApplyCacheService.updateById(watchApplyCache);
        watchRuleLogService.save(log);
        return CommonResponse.success();
    }

    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/queryApplyLog")
    public CommonResponse<?> queryApplyLog(@Valid @RequestBody QueryApplyLogDTO logDTO) {
        return CommonResponse.success(watchRuleLogService.lambdaQuery()
                .eq(SWatchRuleLog::getVersionId, logDTO.getVersionId()).orderByDesc(SWatchRuleLog::getCreateTime).list());
    }

    private void changeUser(List<InstructionApplyInfoDTO> applyInfoList, Long curId, Long changeId) {
        applyInfoList.stream().filter(item -> item.getUserId().equals(curId)).forEach(item -> {
            item.setUserId(changeId);
        });
    }

}
