package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.ins.SaveInsGroupDTO;
import com.ht.cloud.model.entity.BInstruction;
import com.ht.cloud.model.entity.BInstructionGroup;
import com.ht.cloud.model.entity.SInstructionUpdateLog;
import com.ht.cloud.model.enums.InstructionApplyStatus;
import com.ht.cloud.model.enums.OperateTypeEnum;
import com.ht.cloud.service.IBInstructionGroupService;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.ISInstructionUpdateLogService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.annotations.Param;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 指令分组
 */
@Slf4j
@RestController
@RequestMapping("instructionGroup")
public class InstructionGroupController {

    @Autowired
    private IBInstructionGroupService instructionGroupService;

    @Autowired
    private IBInstructionService instructionService;

    @Autowired
    private ISInstructionUpdateLogService instructionUpdateLogService;

    @PostMapping("/saveOrUpdate")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> saveOrUpdate(@Valid @RequestBody SaveInsGroupDTO dataDto) {
        Long curUserId = StpUtil.getLoginIdAsLong();
        LocalDateTime now = LocalDateTime.now();
        boolean isAdd = ObjectUtil.isEmpty(dataDto.getId());
        BInstructionGroup instructionGroup;
        if (isAdd) {
            instructionGroup = new BInstructionGroup();
            instructionGroup.setCreateUserId(curUserId);
            instructionGroup.setCreateTime(now);
            BInstructionGroup dbInstructionGroup = instructionGroupService.lambdaQuery().eq(BInstructionGroup::getSatelliteId, dataDto.getSatelliteId())
                    .eq(BInstructionGroup::getCode, dataDto.getCode())
                    .eq(BInstructionGroup::getName, dataDto.getName()).last(SystemGlobalConstant.LAST_ONE).one();
            if (ObjectUtil.isNotNull(dbInstructionGroup)) {
                return CommonResponse.error("分组已存在！！！" + dataDto.getCode() + dataDto.getName());
            }
        } else {
            instructionGroup = instructionGroupService.getById(dataDto.getId());
            if (ObjectUtil.isNull(instructionGroup)) {
                return CommonResponse.error("分组ID错误！！！");
            }
        }
        BeanUtil.copyProperties(dataDto, instructionGroup);
        instructionGroup.setUpdateUserId(curUserId);
        instructionGroup.setUpdateTime(now);
        instructionGroupService.saveOrUpdate(instructionGroup);
        return CommonResponse.success();
    }


    /**
     * 获取分组列表
     *
     * @param satelliteId
     * @return
     */
    @PostMapping("/getList")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> getList(@Param("satelliteId") Long satelliteId) {
        List<BInstructionGroup> instructionGroupList = instructionGroupService.lambdaQuery().select(BInstructionGroup::getCode, BInstructionGroup::getName, BInstructionGroup::getId, BInstructionGroup::getDescription).eq(BInstructionGroup::getSatelliteId, satelliteId).orderByAsc(BInstructionGroup::getCode).list();
        instructionGroupList.forEach(item -> {
            item.setGroupInfo(item.showCode());
        });
        return CommonResponse.success(instructionGroupList);
    }

    @PostMapping("/getMapping")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<Map<Long, String>> getList() {
        return CommonResponse.success(instructionGroupService.lambdaQuery().select(BInstructionGroup::getName, BInstructionGroup::getCode, BInstructionGroup::getId)
                .list().stream().collect(Collectors.toMap(BInstructionGroup::getId, BInstructionGroup::showCode)));
    }

    @PostMapping("/remove")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> saveOrUpdate(@Param("groupId") Long groupId) {
        BInstructionGroup instructionGroup = instructionGroupService.getById(groupId);
        if (ObjectUtil.isNull(instructionGroup)) {
            return CommonResponse.error("分组ID错误！！！");
        }
        List<BInstruction> instructionList = instructionService.lambdaQuery()
                .select(BInstruction::getId, BInstruction::getStatus)
                .eq(BInstruction::getGroupId, groupId).list();
        if (CollectionUtil.isEmpty(instructionList)) {
            instructionGroupService.removeById(groupId);
        } else {
            long handleCount = instructionList.stream().filter(item -> InstructionApplyStatus.VERIFY.equals(item.getStatus()) || InstructionApplyStatus.APPLY.equals(item.getStatus())).count();
            if (handleCount > 0) {
                return CommonResponse.error("存在未审批的指令，禁止删除");
            }
            /*  批量删除指令申请 */
            Long curUserId = StpUtil.getLoginIdAsLong();
            LocalDateTime now = LocalDateTime.now();
            List<SInstructionUpdateLog> updateLogList = new ArrayList<>();
            instructionList.forEach(bInstruction -> {
                SInstructionUpdateLog log = new SInstructionUpdateLog();
                log.setInsId(bInstruction.getId());
                log.setInsStatus(InstructionApplyStatus.VERIFY);
                log.setOperateType(OperateTypeEnum.DELETE);
                log.setCreateUserId(curUserId);
                log.setCreateTime(now);
                log.setDescription("批量指令删除申请");
                updateLogList.add(log);
            });
            instructionService.lambdaUpdate()
                    .set(BInstruction::getOperateType, OperateTypeEnum.DELETE)
                    .set(BInstruction::getStatus, InstructionApplyStatus.VERIFY)
                    .in(BInstruction::getId, instructionList.stream().map(item -> item.getId()).collect(Collectors.toList())).update();
            instructionUpdateLogService.saveBatch(updateLogList);
        }
        return CommonResponse.success();
    }

}