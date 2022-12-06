package com.ht.cloud.lifecycle;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ErrorInsTypeEnum;
import com.ht.cloud.enums.WatchTargetEnum;
import com.ht.cloud.enums.WatchTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StringUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IBInstructionService instructionService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBCustomizedParamService customizedParamService;

    @Autowired
    private IBWatchRuleService watchRuleService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    ISUserService userService;

    @Autowired
    private IBErrorInstructionService errorInstructionService;

    @Override
    public void run(ApplicationArguments args) {
        this.cacheInstructionIdBInstructionMap();
        this.initParamCodeMap();
        this.initWatchRuleMap();
        this.initErrorInsMap();
        this.initSystemUser();
    }

    private void initErrorInsMap() {
        log.info("缓存故障指令信息到Redis");
        Map<String, Long> writeMap = new HashMap<>();
        errorInstructionService.lambdaQuery().eq(BErrorInstruction::getType, ErrorInsTypeEnum.ERROR_INS).list().forEach(item->{
            writeMap.put(item.getId().toString(), item.getInstructionId());
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_INSTRUCTION_ERROR_INSTRUCTION, writeMap);
    }

    private void initSystemUser() {
        ServiceUtil.util.setSystemUser(userService.lambdaQuery().eq(SUser::getUsername,"system").last(SystemGlobalConstant.LAST_ONE).one());
        log.info("初始化系统用户{}",ServiceUtil.util.getSystemUser().getUsername());
    }

    /**
     * 缓存key-instructionId,value-BInstruction的Map
     */
    public void cacheInstructionIdBInstructionMap() {
        log.info("缓存指令ID#指令代号到Redis");
        Map<String, String> writeMap = instructionService.lambdaQuery().select(BInstruction::getId,BInstruction::getCode,BInstruction::getName).list().stream().collect(Collectors.toMap(e -> e.getId().toString(), e -> JacksonUtil.toJsonString(e)));
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, writeMap);
    }

    private void initParamCodeMap() {
        List<BSatellite> satelliteList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        satelliteList.forEach(satellite -> {
            Map<String, String> writeMap = new HashMap<>();
            String redisKey = RedisGlobalConstant.HASH_SMC_INSTRUCTION_PARAM;
            paramService.lambdaQuery().select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId, BParam::getProcDesc).eq(BParam::getSatelliteId, satellite.getId()).list()
                    .forEach(item -> {
                        writeMap.put(item.getId().toString(), JacksonUtil.toJsonString(item));
                    });
            customizedParamService.lambdaQuery().select(BCustomizedParam::getId, BCustomizedParam::getParaCode, BCustomizedParam::getParaName, BCustomizedParam::getSatelliteId).eq(BCustomizedParam::getSatelliteId, satellite.getId()).list()
                    .forEach(item->{
                        writeMap.put(item.getId().toString(), JacksonUtil.toJsonString(item));
                    });
            redisService.hSetAll(redisKey, writeMap);
            log.info("初始化参数到Redis =={}" ,satellite.getCnName());
        });
    }

    private void initWatchRuleMap() {
        log.info("初始化指令前后判到Redis");
        List<WatchTargetEnum> watchTypeEnumList = Arrays.asList(
                WatchTargetEnum.DIRECT_INS_COM,
                WatchTargetEnum.INDIRECT_INS_COM,
                WatchTargetEnum.PROGRAM_DATA_BLOCK_COM,
                WatchTargetEnum.PROGRAM_INS_BLOCK_COM,
                WatchTargetEnum.DIRECT_INS_PRI,
                WatchTargetEnum.ERROR_INS_GROUP_PRI,
                WatchTargetEnum.ERROR_INS_PRI);
        /* type + typeId 每种类型只对应一条数据*/
        watchRuleService.lambdaQuery().in(BWatchRule::getTarget, watchTypeEnumList).eq(BWatchRule::isStatus, true).list()
                .stream().collect(Collectors.groupingBy(BWatchRule::getSatelliteId)).forEach((satelliteId, watchRuleList) -> {
                    Map<String, Object> writeMap = new HashMap<>();
                    watchRuleList.forEach(item -> {
                        writeMap.put(String.format(StringUtil.RULE_KEY_FMT, item.getType().getType(), item.getTypeId()),
                                JacksonUtil.toJsonString(item));
                    });
                    String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_WATCH_RULE_SATELLITE_ID, satelliteId);
                    redisService.hSetAll(redisKey, writeMap);
                });
    }

}



