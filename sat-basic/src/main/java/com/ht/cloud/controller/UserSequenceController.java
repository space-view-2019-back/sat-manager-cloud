package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.BUserSequenceInstruction;
import com.ht.cloud.model.entity.RUserSequence;
import com.ht.cloud.service.IBUserSequenceInstructionService;
import com.ht.cloud.service.IRUserSequenceService;
import com.ht.cloud.utils.ExtendedStpUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/userSequence")
public class UserSequenceController {
    @Autowired
    private IRUserSequenceService userSequenceService;
    @Autowired
    private IBUserSequenceInstructionService userSequenceInstructionService;
    @Autowired
    private UserController userController;

    @RequestMapping(value = "/saveOrUpdate")
    @SaCheckPermission(value = "instructionManagement:display")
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

    /**
     * 查询用户指令序列
     */
    @RequestMapping(value = "/list")
    @SaCheckPermission(value = "insManagement:display")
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
    @SaCheckPermission(value = "instructionManagement:display")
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
