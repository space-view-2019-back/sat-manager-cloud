package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.ins.BatchSaveInstructionSeqDTO;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BUserSequenceInstruction;
import com.ht.cloud.model.entity.RUserSequence;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.ExtendedStpUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MD5Utils;
import com.ht.cloud.utils.StrUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/userSequence")
public class UserSequenceController {
    @Autowired
    private IRUserSequenceService userSequenceService;
    @Autowired
    private IBUserSequenceInstructionService userSequenceInstructionService;

    @Autowired
    private UserController userController;

    @Autowired
    private IBInstructionService instructionService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBSatelliteService satelliteService;

    @RequestMapping(value = "/saveOrUpdate")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<?> saveOrUpdate(@RequestBody RUserSequence userSequence, HttpServletRequest request) {
        if (ObjectUtil.isNull(userSequence)) {
            return CommonResponse.error("传入的用户序列对象为空！");
        }

        /* 判断传入序列是否已存在 */
        Long userSequenceId = userSequence.getId();
        if (ObjectUtil.isNull(userSequenceId)) {
            /* 传入序列不存在，生成序列id */
            userSequenceId = IdUtil.getSnowflake(0, 0).nextId();
        } else {
            /* 传入序列已存在,删除原序列数据 */
            this.remove(userSequenceId);
        }

        /* 存储新的用户序列指令 */
        List<BUserSequenceInstruction> userSequenceInstructions = userSequence.getUserSequenceInstructions();
        AtomicInteger sort = new AtomicInteger();
        Long finalUserSequenceId = userSequenceId;
        userSequenceInstructions.forEach(userSequenceInstruction -> {
            userSequenceInstruction.setId(IdUtil.getSnowflake(0, 0).nextId());
            userSequenceInstruction.setSort(sort.getAndIncrement());
            userSequenceInstruction.setUserSequenceId(finalUserSequenceId);
        });
        this.userSequenceInstructionService.saveBatch(userSequenceInstructions);

        /* 存储新的用户序列 */
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        userSequence.setId(userSequenceId);
        userSequence.setUserId(userId);
        userSequence.setInsertTime(LocalDateTime.now());
        this.userSequenceService.saveOrUpdate(userSequence);

        return CommonResponse.success();
    }

    @RequestMapping(value = "/batchSave")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<?> saveOrUpdate(@RequestBody BatchSaveInstructionSeqDTO seqDTO) {
        BSatellite satellite = satelliteService.getById(seqDTO.getSatelliteId());
        if (ObjectUtil.isNull(satellite)) {
            return CommonResponse.error("文件名未读取到卫星标识");
        }
        String redisKey = String.format("%s_%s_%s", "importExcel", satellite.getCnName(), StpUtil.getLoginIdAsLong());
        if (redisService.hasKey(redisKey)) {
            return CommonResponse.error("正在导入,请勿重复操作");
        }

        Long curUserId = StpUtil.getLoginIdAsLong();
        //加密校对（卫星ID+内容+用户ID+用户设备），避免修改参数
        String signKey = MD5Utils.toMD5(satellite.getId() + JacksonUtil.toJsonString(seqDTO.getDataList()) + curUserId + StpUtil.getLoginDevice());
        if (!StrUtil.equals(signKey, seqDTO.getSignKey())) {
            return CommonResponse.error("签名错误");
        }
        redisService.set(redisKey, Boolean.TRUE.toString());
        LocalDateTime now = LocalDateTime.now();
        try {
            List<RUserSequence> userSequences = new ArrayList<>();
            List<BUserSequenceInstruction> userSequenceInstructions = new ArrayList<>();
            seqDTO.getDataList().forEach(groupDto -> {
                RUserSequence userSequence = groupDto.transSeq(curUserId, now);
                userSequence.setSatelliteId(satellite.getId());
                userSequences.add(userSequence);
                AtomicInteger sort = new AtomicInteger(1);
                groupDto.getSeqList().stream().forEach(seqInfo -> {
                    BUserSequenceInstruction userSequenceInstruction = seqInfo.transSeqIns();
                    userSequenceInstruction.setSort(sort.getAndIncrement());
                    userSequenceInstruction.setUserSequenceId(userSequence.getId());
                    userSequenceInstructions.add(userSequenceInstruction);
                });
            });
            userSequenceService.saveBatch(userSequences);
            userSequenceInstructionService.saveBatch(userSequenceInstructions);
        } catch (Exception e) {
            log.error("导入失败", e);
            return CommonResponse.error("导入失败");
        } finally {
            redisService.del(redisKey);
        }
        return CommonResponse.success();
    }

    /**
     * 查询用户指令序列
     */
    @RequestMapping(value = "/list")
    @SaCheckPermission(value = "instructionSend:display")
    public CommonResponse<List<RUserSequence>> list(Long satelliteId, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();

        /* 获取用户对应卫星的指令序列 */
        List<RUserSequence> userSequences = this.userSequenceService
                .lambdaQuery()
                .eq(RUserSequence::getUserId, userId)
                .eq(RUserSequence::getSatelliteId, satelliteId)
                .orderByAsc(RUserSequence::getSort, RUserSequence::getInsertTime)
                .list();

        /* 获取用户指令序列对应的序列指令 */
        if (CollectionUtil.isNotEmpty(userSequences)) {
            List<Long> userSequenceIds = userSequences.stream()
                    .map(RUserSequence::getId)
                    .collect(Collectors.toList());
            Map<Long, List<BUserSequenceInstruction>> idSeqInsList = this.userSequenceInstructionService
                    .lambdaQuery()
                    .in(BUserSequenceInstruction::getUserSequenceId, userSequenceIds)
                    .list()
                    .stream()
                    .collect(Collectors.groupingBy(BUserSequenceInstruction::getUserSequenceId));
            userSequences.forEach(userSequence -> {
                Long userSequenceId = userSequence.getId();
                /* 根据sort排序用户序列指令 */
                userSequence.setUserSequenceInstructions(
                        idSeqInsList.get(userSequenceId)
                                .stream()
                                .sorted(Comparator.comparing(BUserSequenceInstruction::getSort))
                                .collect(Collectors.toList())
                );

            });
        }
        return CommonResponse.success(userSequences);

    }

    @RequestMapping(value = "/remove")
    @SaCheckPermission(value = "instructionSend:manage")
    public CommonResponse<?> remove(Long id) {
        /* 删除原用户序列指令 */
        this.userSequenceInstructionService
                .lambdaUpdate()
                .eq(BUserSequenceInstruction::getUserSequenceId, id)
                .remove();
        /* 删除原用户序列 */
        this.userSequenceService.removeById(id);
        return CommonResponse.success();
    }

}
