package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.DingTalkMessage;
import com.ht.cloud.model.dto.InsAppRejectDto;
import com.ht.cloud.model.dto.QueryEfTemplateDetailDto;
import com.ht.cloud.model.dto.QueryInsAppDto;
import com.ht.cloud.model.dto.SendEfTemplateRequestDto;
import com.ht.cloud.model.entity.BInstructionApplication;
import com.ht.cloud.model.entity.BInstructionTemplate;
import com.ht.cloud.model.entity.RTelemetryPlanInstruction;
import com.ht.cloud.model.enums.DingTalkLogEnum;
import com.ht.cloud.model.vo.ef.*;
import com.ht.cloud.service.IBInstructionApplicationService;
import com.ht.cloud.service.IBInstructionTemplateService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.utils.*;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;


@Slf4j
@RestController
@RequestMapping("/instructionApplication")
public class InstructionApplicationController {

    @Autowired
    public IBInstructionTemplateService instructionTemplateService;
    @Autowired
    private IBInstructionApplicationService instructionApplicationService;
    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;
    @Autowired
    private InstructionTemplateController instructionTemplateController;

    @PostMapping(value = "/listPage")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<Page<BInstructionApplication>> listPage(@RequestBody QueryInsAppDto queryInsAppDto) {
        return CommonResponse.success(instructionApplicationService.listPage(queryInsAppDto));
    }

    @PostMapping(value = "/reject")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> reject(@RequestBody @Valid InsAppRejectDto rejectDto) {
        BInstructionApplication instructionApplication = instructionApplicationService.lambdaQuery().eq(BInstructionApplication::getApplicationId, rejectDto.getDataId())
                .isNull(BInstructionApplication::getHandleTime)
                .one();
        if (ObjectUtil.isNull(instructionApplication)) {
            return CommonResponse.error("当前ID不允许拒绝，请检查状态");
        }
        instructionApplicationService.lambdaUpdate()
                .eq(BInstructionApplication::getApplicationId, rejectDto.getDataId())
                .set(BInstructionApplication::getHandleTime, LocalDateTime.now())
                .set(BInstructionApplication::getAcceptStatus, Boolean.FALSE)
                .set(BInstructionApplication::getAcceptDesc, rejectDto.getDescription())
                .set(BInstructionApplication::getHandleUser, ExtendedStpUtil.getLoginInfo().getNickname())
                .update();
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            acceptResult(rejectDto.getDataId(), true);
        });
        return CommonResponse.success();
    }

    /**
     * 指令上注申请结果
     *
     * @param applicationId
     * @return
     */
    @GetMapping(value = "/acceptResult")
    public CommonResponse<AppAcceptResultVo> acceptResult(@RequestParam("applicationId") Long applicationId, @RequestParam("notifyEf") boolean notifyEf) {
        BInstructionApplication instructionApplication = instructionApplicationService.lambdaQuery().select(BInstructionApplication::getApplicationId
                , BInstructionApplication::getAcceptStatus, BInstructionApplication::getAcceptDesc).eq(BInstructionApplication::getApplicationId, applicationId).one();
        if (ObjectUtil.isNull(instructionApplication)) {
            return CommonResponse.error("未匹配到申请ID");
        }
        AppAcceptResultVo appAcceptResultVo = AppAcceptResultVo.makeResult(instructionApplication);
        if (notifyEf) {
            SatHttpUtil.execute(ServiceUtil.util.getInsAppNotify(), JacksonUtil.toJsonString(appAcceptResultVo), null);
        }
        return CommonResponse.success(appAcceptResultVo);
    }

    /**
     * 指令上注结果
     *
     * @param applicationId
     * @return
     */
    @GetMapping(value = "/sendResult")
    public CommonResponse<AppSendResultVo> sendResult(@RequestParam("applicationId") Long applicationId, boolean notifyEf) {
        BInstructionApplication instructionApplication = instructionApplicationService.lambdaQuery().select(BInstructionApplication::getApplicationId, BInstructionApplication::getSatelliteId).eq(BInstructionApplication::getApplicationId, applicationId).one();
        if (ObjectUtil.isNull(instructionApplication)) {
            return CommonResponse.error("未匹配到申请ID");
        }
        List<RTelemetryPlanInstruction> planInstructionList = telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getApplicationId, applicationId)
                .orderByDesc(RTelemetryPlanInstruction::getSort)
                .list();
        AppSendResultVo appSendResultVo = AppSendResultVo.makeResult(applicationId, planInstructionList);
        if (notifyEf) {
            SatHttpUtil.execute(ServiceUtil.util.getInsUploadNotify(), JacksonUtil.toJsonString(appSendResultVo), null);
        }
        return CommonResponse.success(appSendResultVo);
    }

    /**
     * 指令上注申请提交
     *
     * @param requestDto
     * @return
     */
    @PostMapping(value = "/submit")
    public CommonResponse<AppSendResultVo> submit(@RequestBody @Valid SendEfTemplateRequestDto requestDto) {
        List<EfInsTempVo> responseList = instructionTemplateController.getAssignList(new QueryEfTemplateDetailDto(requestDto.getTemplateId())).getInfo();
        if (CollectionUtil.isEmpty(responseList)) {
            return CommonResponse.errorMsg("未匹配到指令模板：" + requestDto.getTemplateId());
        }
        //这里做输入值的校验
        EfInsTempVo efInsTempVo = responseList.get(0);
        Map<Long, String> templateOptionMap = requestDto.getTemplateOptionMap();
        String templateOption = JacksonUtil.toJsonString(templateOptionMap);
        for (EfBlockCategoryVo efBlockCategoryVo : efInsTempVo.getTemplateDetailList()) {
            //指令快校验
            if (CollectionUtil.isNotEmpty(efBlockCategoryVo.getInstructionBlockList())) {
                for (EfInstructionBlockVo instructionBlockVo : efBlockCategoryVo.getInstructionBlockList()) {
                    if (templateOptionMap.containsKey(instructionBlockVo.getId())) {
                        String selectedOption = templateOptionMap.get(instructionBlockVo.getId());
                        String instructionOption = instructionBlockVo.getInstructionOption();
                        switch (instructionBlockVo.getInstructionType()) {
                            case 2: // 可选指令:
                            {
                                String instructionCode = JacksonUtil.jsonToMap(instructionOption, String.class, String.class).get(selectedOption);
                                if (StrUtil.isBlank(instructionCode)) {
                                    return CommonResponse.errorMsg("指令块【可选指令】填写异常！" + instructionBlockVo.getId() + "=>" + selectedOption);
                                }
                            }
                            break;
                            case 3: // 用户输入指令:
                            {
                                if (!selectedOption.matches("([0-9A-F]{2})+")) {
                                    return CommonResponse.errorMsg("指令块【自定义指令】填写异常！" + instructionBlockVo.getId() + "=>" + selectedOption);
                                }
                            }
                            break;
                            default:
                                return CommonResponse.errorMsg("指令块填写异常，不存在的instructionType！" + instructionBlockVo.getInstructionType());
                        }
                    }
                    templateOptionMap.remove(instructionBlockVo.getId());
                }
            }
            //数据库快校验
            if (CollectionUtil.isNotEmpty(efBlockCategoryVo.getDataBlockList())) {
                for (EfDataBlockDetailVo efDataBlockDetailVo : efBlockCategoryVo.getDataBlockList()) {
                    if (CollectionUtil.isNotEmpty(efDataBlockDetailVo.getDataBlockType().getDataBlockTypeDetailList())) {
                        for (EfDataBlockTypeDetailVo efDataBlockTypeDetailVo : efDataBlockDetailVo.getDataBlockType().getDataBlockTypeDetailList()) {
                            if (templateOptionMap.containsKey(efDataBlockTypeDetailVo.getId())) {
                                String selectedOption = templateOptionMap.get(efDataBlockTypeDetailVo.getId());
                                String valueOption = efDataBlockTypeDetailVo.getValueOption();
                                switch (efDataBlockTypeDetailVo.getValueType()) {
                                    case SELECT -> {
                                        // 可选值
                                        String blockData = JacksonUtil.jsonToMap(valueOption, String.class, String.class).get(selectedOption);
                                        if (StrUtil.isBlank(blockData)) {
                                            return CommonResponse.errorMsg("数据域【可选项】填写异常！" + efDataBlockTypeDetailVo.getId());
                                        }
                                    }
                                    case CUSTOM_INPUT, DATA_BLOCK -> {
                                        if (StrUtil.isNotBlank(efDataBlockTypeDetailVo.getValueRegex())) {
                                            if (!selectedOption.matches(efDataBlockTypeDetailVo.getValueRegex())) {
                                                return CommonResponse.errorMsg("数据域【" + efDataBlockTypeDetailVo.getValueType().getDesc() + "】填写异常！" + efDataBlockTypeDetailVo.getId() + "@" + efDataBlockTypeDetailVo.getValueRegex());
                                            }
                                        } else {
                                            if (!selectedOption.matches("[0-9A-F]{" + efDataBlockTypeDetailVo.getByteLength() * 2 + "}")) {
                                                return CommonResponse.errorMsg("数据域【" + efDataBlockTypeDetailVo.getValueType().getDesc() + "】填写异常！" + efDataBlockTypeDetailVo.getId());
                                            }
                                        }

                                    }
                                    case ANGLE_CONVERT -> {
                                        String regex = "-?(?:\\d+|\\d*\\.\\d+)";
                                        if (!RegexUtil.matches(selectedOption, regex)) {
                                            return CommonResponse.errorMsg("数据域【角度转换】填写异常！" + efDataBlockTypeDetailVo.getId());
                                        }
                                    }
                                    default -> {
                                        return CommonResponse.errorMsg("【" + efDataBlockTypeDetailVo.getValueType().getDesc() + "】支持填写异常！" + efDataBlockTypeDetailVo.getId());
                                    }
                                }
                                templateOptionMap.remove(efDataBlockTypeDetailVo.getId());
                            }
                        }
                    }
                }
            }
        }
        if (CollectionUtil.isNotEmpty(templateOptionMap)) {
            return CommonResponse.errorMsg("数据域【ID】填写异常！" + JacksonUtil.toJsonString(templateOptionMap));
        }
        BInstructionTemplate instructionTemplate = instructionTemplateService.getById(requestDto.getTemplateId());
        //相同的时间点不允许重复申请
        long count = instructionApplicationService.lambdaQuery()
                .eq(BInstructionApplication::getApplicationId, requestDto.getApplicationId()).count();
        if (count > 0) {
            return CommonResponse.errorMsg("【当前ID】已申请过指令上注！" + requestDto.getApplicationId());
        }
        //相同的时间点不允许重复申请
        count = instructionApplicationService.lambdaQuery()
                .eq(BInstructionApplication::getSatelliteId, instructionTemplate.getSatelliteId())
                .eq(BInstructionApplication::getTemplateId, requestDto.getTemplateId())
                .eq(BInstructionApplication::getStartTime, requestDto.getStartTime()).count();
        if (count > 0) {
            return CommonResponse.errorMsg("【当前时间点】已申请过指令上注！" + LocalDateTimeUtil.formatNormal(requestDto.getStartTime()));
        }

        BInstructionApplication instructionApplication = new BInstructionApplication(requestDto.getTemplateId(), instructionTemplate.getSatelliteId(), requestDto.getApplicationId()
                , requestDto.getStartTime(), requestDto.getTaskDuration(), requestDto.getDescription(), templateOption);
        instructionApplicationService.save(instructionApplication);

        CachedThreadPoolSingleton.getInstance().execute(() -> {
            DingTalkMessage dingMsg = new DingTalkMessage(instructionApplication.getSatelliteId(), "8511-指令上注申请",
                    "发起原因【" + instructionApplication.getDescription() + "】，请及时处理！！！", DingTalkLogEnum.INS_UPLOAD_APP.getValue());
            dingMsg.setLevel(1);
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(dingMsg.getSatelliteId())), dingMsg);
        });

        return CommonResponse.success();
    }

}
