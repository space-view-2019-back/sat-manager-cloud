package com.ht.cloud;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@Slf4j
@ActiveProfiles("testMode")
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatDataMigrateApplicationTests {

    @Autowired
    private IPGBParamService pgBParamService;

    @Autowired
    private IMSBParamService msBParamService;

    @Autowired
    private IPGBCurveService pgBCurveService;

    @Autowired
    private IMSBCurveService msBCurveService;

    @Autowired
    private IPGBCurvePointService pgBCurvePointService;

    @Autowired
    private IMSBCurvePointService msBCurvePointService;

    @Autowired
    private IPGBPackageService pgBPackageService;

    @Autowired
    private IMSBPkgService msBPkgService;

    @Autowired
    private IMSBCommandService msBCommandService;

    @Autowired
    private IPGBInstructionService pgBInstructionService;

    @Autowired
    private IPGOldBParamService pgOldBParamService;

    @Autowired
    private IPGBParamRuleService pgBParamRuleService;

    @Autowired
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private ITDBParamDataService tdParamDataService;

    @Autowired
    private IPGOldBParamDataService pgOldParamDataService;

    @Autowired
    private IPGBParamDataService pgParamDataService;

    @Autowired
    private IPGBSatelliteService pgSatelliteService;

    @Autowired
    private IRedisService redisService;

    final Long satelliteId = 1L;

    @Test
    public void createAndPartition() {
        tdFrameDataService.createSTable();
        tdParamDataService.createSTable();
        ThreadUtil.safeSleep(2000);
        tdFrameDataService.partition();
        tdParamDataService.partition();
    }

    @Test
    public void pgParamDataToTd() {
        // final int batchSize = 500000;
        long satelliteId = 13L;
        final int batchSize = 1000;
        /* 同步某时刻之后的数据到TD */
        LocalDateTime lastSyncTime = DateUtil.toLocalDateTime("2022-01-01 00:00:00");

        BSatellite satellite = pgSatelliteService.getById(satelliteId);
        String satelliteCnName = satellite.getCnName();

        LambdaQueryWrapper<BParamData> pgQueryWrapper = Wrappers.lambdaQuery(BParamData.class);
        pgQueryWrapper.eq(BParamData::getSatelliteId, satelliteId).ge(BParamData::getInsertTime, lastSyncTime);

        /* 获取卫星待迁移数据数 */
        int totalMigrateNum = this.pgParamDataService.count(pgQueryWrapper);
        int totalMigrateCount = (int) Math.ceil(totalMigrateNum * 1.0 / batchSize);

        if (totalMigrateCount == 0) {
            log.info("PG—TD迁移服务：卫星{}不存在待迁移数据..", satelliteCnName);
            return;
        }

        log.info("PG—TD迁移服务：检测到卫星{}，存在{}条待迁移数据...", satelliteCnName, totalMigrateNum);
        for (int count = 0; count < totalMigrateCount; count++) {
            /* 每次查询batchSize条数据 */
            int offset = count * batchSize;
            log.info("PG—TD迁移服务：正在迁移卫星{}中{}到{}条，总数{},迁移数据...", satelliteCnName, offset, offset + batchSize, totalMigrateNum);
            pgQueryWrapper.last(String.format(" limit %s offset %s", batchSize, offset));
            List<BParamData> paramDataListToMigrate = this.pgParamDataService.list(pgQueryWrapper);

            /* 将查询出的数据转成JSON放入Redis，等待同步服务同步 */
            List<String> paramDataJsonListToMigrate = new ArrayList<>();
            paramDataListToMigrate.forEach(paramDataJsonToMigrate -> paramDataJsonListToMigrate.add(JacksonUtil.toJsonString(paramDataJsonToMigrate)));
            redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_TD, paramDataJsonListToMigrate.toArray());
        }
        log.info("PG—TD迁移服务：卫星{}迁移数据已迁移完成...", satelliteCnName);
    }

    @Test
    public void oldPgParamDataToTd() {
        List<PGOldBParam> pgOldBParams = pgOldBParamService.list();
        Map<String, PGOldBParam> idPGOldBParamMap = pgOldBParams.stream().collect(Collectors.toMap(PGOldBParam::getId, e -> e));
        Map<String, PGBParam> combineIdPGBParamMap = pgBParamService.list().stream().collect(Collectors.toMap(e -> e.getSatelliteId() + "_" + e.getParaCode(), e -> e));

        LocalDateTime startTime = DateUtil.toLocalDateTime("2021-01-01 00:00:00");
        // LocalDateTime startTime = DateUtil.toLocalDateTime("2021-04-24 00:00:00");
        LocalDateTime targetTime = DateUtil.toLocalDateTime("2022-02-18 00:00:00");
        while (startTime.isBefore(targetTime)) {
            List<PGOldBParamData> paramDataList = pgOldParamDataService.lambdaQuery()
                    .eq(PGOldBParamData::getSatelliteId, 4)
                    .between(PGOldBParamData::getInsertTime, startTime, startTime.plusDays(1))
                    .list();
            List<String> tdParamDataJsonList = new ArrayList<>();
            for (PGOldBParamData pgOldBParamData : paramDataList) {
                BParamData paramData = new BParamData();
                paramData.setId(pgOldBParamData.getId());
                paramData.setRawValue(pgOldBParamData.getRawValue());
                if (ObjectUtil.isNotNull(pgOldBParamData.getParaValue()) && !("源码值类型翻译异常！").equals(pgOldBParamData.getParaValue())) {
                    paramData.setParamValue(Double.valueOf(pgOldBParamData.getParaValue()));
                    if (paramData.getParamValue().isNaN()) {
                        paramData.setParamValue(null);
                    }
                }
                paramData.setParamValueDetail(pgOldBParamData.getParaValueDetail());
                paramData.setDelayFlag(pgOldBParamData.getDelayFlag().equals(0));
                paramData.setErrorFlag(Short.valueOf(pgOldBParamData.getErrorFlag().toString()));
                paramData.setSatelliteTime(pgOldBParamData.getSatelliteTime());
                paramData.setSatelliteTimestamp(Timestamp.valueOf(pgOldBParamData.getSatelliteTime()));
                paramData.setInsertTime(pgOldBParamData.getInsertTime());
                paramData.setInsertTimestamp(Timestamp.valueOf(pgOldBParamData.getInsertTime()));
                paramData.setSatelliteId(Long.valueOf(pgOldBParamData.getSatelliteId()));
                paramData.setTelemetryPlanId(null);
                paramData.setDeleteFlag(false);

                PGOldBParam pgOldBParam = idPGOldBParamMap.get(pgOldBParamData.getParamId());
                PGBParam pgbParam = combineIdPGBParamMap.get(pgOldBParam.getSatelliteId() + "_" + pgOldBParam.getParaCode());
                paramData.setParamId(pgbParam.getId());
                tdParamDataJsonList.add(JacksonUtil.toJsonString(paramData));
            }
            if (CollectionUtil.isNotEmpty(tdParamDataJsonList)) {
                redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_TD, tdParamDataJsonList.toArray());
                ThreadUtil.safeSleep(10000);
            }

            log.info("当前日期:{}", DateUtil.formatByDefault(startTime));
            startTime = startTime.plusDays(1);
        }
    }

    @Test
    public void migrateAll() {
        this.migrateBParam();
        this.migrateBCurve();
        this.migrateBCurvePoint();
        this.migrateBPackage();
        this.migrateBCommand();
    }

    /**
     * 迁移b_param表数据
     */
    @Test
    public void migrateBParam() {
        List<PGBParam> pgParams = pgBParamService.lambdaQuery().eq(PGBParam::getSatelliteId, satelliteId).list();
        List<MSBParam> msParams = msBParamService.list();
        if (CollectionUtil.isEmpty(pgParams)) {
            /* 若PG库中无对应卫星参数，则直接迁移 */
            List<PGBParam> pgbParamsToSave = new ArrayList<>();
            msParams.forEach(msParam -> {
                int actualByteLen = 0;
                Integer offset1 = msParam.getOffset1();
                actualByteLen = offset1 > -1 ? 1 : actualByteLen;
                Integer offset2 = msParam.getOffset2();
                actualByteLen = offset2 > -1 ? 2 : actualByteLen;
                Integer offset3 = msParam.getOffset3();
                actualByteLen = offset3 > -1 ? 3 : actualByteLen;
                Integer offset4 = msParam.getOffset4();
                actualByteLen = offset4 > -1 ? 4 : actualByteLen;

                String paraCode = msParam.getParaCode();
                Integer scheduledByteLen = msParam.getParaLen();
                String paraMask = msParam.getParaMask();
                String paraName = msParam.getParaName();
                if (actualByteLen != scheduledByteLen) {
                    log.error("参数{}__{}，offset与paraLen不符,offset：{}、{}、{}、{},paraLen：{}，已将paraLen校准为{}", paraCode, paraName, offset1, offset2, offset3, offset4, scheduledByteLen, actualByteLen);
                    scheduledByteLen = actualByteLen;
                }
                String tempParaMask = paraMask.replaceAll("0x", "");
                if (tempParaMask.length() >> 1 != actualByteLen) {
                    log.error("参数{}__{},paraMask与校准后paraLen仍不符，paramMask：{}，paraLen：{}", paraCode, paraName, paraMask, scheduledByteLen);
                }

                PGBParam tempPGParam = new PGBParam();
                tempPGParam.setParaCode(paraCode);
                tempPGParam.setParaName(paraName);
                tempPGParam.setParaValueType(msParam.getParaValueType());
                tempPGParam.setRawValueType(msParam.getRawValueType());
                tempPGParam.setParaLen(scheduledByteLen);
                tempPGParam.setParaOffset(offset1);
                tempPGParam.setParaMask(paraMask);
                tempPGParam.setProcId(msParam.getProcId());
                tempPGParam.setProcDesc(msParam.getProcDesc());
                tempPGParam.setUpdateTime(msParam.getUpdateTime());
                tempPGParam.setParaUnit(msParam.getParaUnit());
                tempPGParam.setMinValue(Double.valueOf(msParam.getMinValue()));
                tempPGParam.setMaxValue(Double.valueOf(msParam.getMaxValue()));
                tempPGParam.setSatelliteId(satelliteId);
                pgbParamsToSave.add(tempPGParam);
            });
            pgBParamService.saveBatch(pgbParamsToSave);
        } else {
            /* 若PG库中有对应卫星参数，则保留原参数id迁移 */
            /* 删除pg库中老数据 */
            pgBParamService.lambdaUpdate().eq(PGBParam::getSatelliteId, satelliteId).remove();
            /* 若PG库中有对应卫星参数，则迁移时不重新生成id，保留pg中原参数id */
            Map<String, Long> pgCodeIdMap = pgParams.stream().collect(Collectors.toMap(PGBParam::getParaCode, PGBParam::getId));
            List<PGBParam> pgbParamsToSave = new ArrayList<>();
            msParams.forEach(msParam -> {
                int actualByteLen = 0;
                Integer offset1 = msParam.getOffset1();
                actualByteLen = offset1 > -1 ? 1 : actualByteLen;
                Integer offset2 = msParam.getOffset2();
                actualByteLen = offset2 > -1 ? 2 : actualByteLen;
                Integer offset3 = msParam.getOffset3();
                actualByteLen = offset3 > -1 ? 3 : actualByteLen;
                Integer offset4 = msParam.getOffset4();
                actualByteLen = offset4 > -1 ? 4 : actualByteLen;

                String paraCode = msParam.getParaCode();
                Integer scheduledByteLen = msParam.getParaLen();
                String paraMask = msParam.getParaMask();
                String paraName = msParam.getParaName();
                if (actualByteLen != scheduledByteLen) {
                    log.error("参数{}__{}，offset与paraLen不符,offset：{}、{}、{}、{},paraLen：{}，已将paraLen校准为{}", paraCode, paraName, offset1, offset2, offset3, offset4, scheduledByteLen, actualByteLen);
                    scheduledByteLen = actualByteLen;
                }
                String tempParaMask = paraMask.replaceAll("0x", "");
                if (tempParaMask.length() >> 1 != actualByteLen) {
                    log.error("参数{}__{},paraMask与校准后paraLen仍不符，paramMask：{}，paraLen：{}", paraCode, paraName, paraMask, scheduledByteLen);
                }

                PGBParam tempPGParam = new PGBParam();
                Long pgOriginId = pgCodeIdMap.get(paraCode);
                if (pgOriginId != null) {
                    tempPGParam.setId(pgOriginId);
                }
                tempPGParam.setParaCode(paraCode);
                tempPGParam.setParaName(paraName);
                tempPGParam.setParaValueType(msParam.getParaValueType());
                tempPGParam.setRawValueType(msParam.getRawValueType());
                tempPGParam.setParaLen(scheduledByteLen);
                tempPGParam.setParaOffset(offset1);
                tempPGParam.setParaMask(paraMask);
                tempPGParam.setProcId(msParam.getProcId());
                tempPGParam.setProcDesc(msParam.getProcDesc());
                tempPGParam.setUpdateTime(msParam.getUpdateTime());
                tempPGParam.setParaUnit(msParam.getParaUnit());
                tempPGParam.setMinValue(Double.valueOf(msParam.getMinValue()));
                tempPGParam.setMaxValue(Double.valueOf(msParam.getMaxValue()));
                tempPGParam.setSatelliteId(satelliteId);
                pgbParamsToSave.add(tempPGParam);
            });
            pgBParamService.saveBatch(pgbParamsToSave);
        }
    }

    /**
     * 迁移曲线表
     */
    @Test
    public void migrateBCurve() {
        /* 移除pg原数据 */
        pgBCurveService.lambdaUpdate().eq(PGBCurve::getSatelliteId, satelliteId).remove();
        /* 读取MS中的BCurve  */
        List<MSBCurve> msBCurves = msBCurveService.list();
        /* 将曲线表数据入库 */
        List<PGBCurve> pgBCurveList = new ArrayList<>();
        msBCurves.forEach(msBCurve -> {
            PGBCurve tempPGBCurve = new PGBCurve();
            tempPGBCurve.setId(msBCurve.getGuId());
            tempPGBCurve.setCode(msBCurve.getCode());
            tempPGBCurve.setCurveDesc(msBCurve.getCurveDesc());
            tempPGBCurve.setPointNum(msBCurve.getPointNum());
            tempPGBCurve.setSatelliteId(satelliteId);
            pgBCurveList.add(tempPGBCurve);
        });
        pgBCurveService.saveBatch(pgBCurveList);
    }

    /**
     * 迁移曲线点表
     */
    @Test
    public void migrateBCurvePoint() {
        /* 移除pg原数据 */
        pgBCurvePointService.lambdaUpdate().eq(PGBCurvePoint::getSatelliteId, satelliteId).remove();
        /* 读取MS中的BCurvePoint  */
        List<MSBCurvePoint> msBCurvePoints = msBCurvePointService.list();
        /* 将曲线点表数据入库 */
        List<PGBCurvePoint> pgBCurvePointList = new ArrayList<>();
        msBCurvePoints.forEach(msBCurvePoint -> {
            PGBCurvePoint tempPGBCurvePoint = new PGBCurvePoint();
            tempPGBCurvePoint.setId(msBCurvePoint.getGuId());
            tempPGBCurvePoint.setCurveId(msBCurvePoint.getGuPid());
            tempPGBCurvePoint.setPointX(Double.valueOf(msBCurvePoint.getPointX()));
            tempPGBCurvePoint.setPointY(Double.valueOf(msBCurvePoint.getPointY()));
            tempPGBCurvePoint.setSatelliteId(satelliteId);
            pgBCurvePointList.add(tempPGBCurvePoint);
        });
        pgBCurvePointService.saveBatch(pgBCurvePointList);
    }

    /**
     * 迁移遥测包表
     */
    @Test
    public void migrateBPackage() {
        /* 移除pg原数据 */
        pgBPackageService.lambdaUpdate().eq(PGBPackage::getSatelliteId, satelliteId).remove();
        /* 读取MS中的BPKG  */
        List<MSBPkg> msBPkgs = msBPkgService.list();
        /* 将遥测包数据入库 */
        List<PGBPackage> pgBPackageList = new ArrayList<>();
        msBPkgs.forEach(msBPkg -> {
            PGBPackage tempPGBPackage = new PGBPackage();
            tempPGBPackage.setId(UUID.randomUUID().toString());
            tempPGBPackage.setPkgFlag(msBPkg.getPkgFlag());
            tempPGBPackage.setPkgLen(msBPkg.getPkgLen());
            tempPGBPackage.setPkgDesc(msBPkg.getPkgDesc());
            tempPGBPackage.setUpdateTime(msBPkg.getUpdateTime());
            tempPGBPackage.setPkgCode(msBPkg.getPkgCode());
            tempPGBPackage.setSatelliteId(satelliteId);
            pgBPackageList.add(tempPGBPackage);
        });
        pgBPackageService.saveBatch(pgBPackageList);
    }

    /**
     * 迁移指令表
     */
    @Test
    public void migrateBCommand() {
        final String indirectInstructionSign = "20060001"; // 间接指令的标志
        /* 移除pg中原数据 */
        pgBInstructionService.lambdaUpdate().eq(PGBInstruction::getSatelliteId, satelliteId).remove();
        /* 读取MS中的BCommand */
        List<MSBCommand> msBCommandList = msBCommandService.list();
        List<PGBInstruction> pgBInstructionList = new ArrayList<>();
        msBCommandList.forEach(msBCommand -> {
            PGBInstruction pgBInstruction = new PGBInstruction();
            pgBInstruction.setSatelliteId(satelliteId);
            String cmdCode = msBCommand.getCmdCode();
            String cmdCodeHeader = cmdCode.substring(0, 1);
            pgBInstruction.setCode(cmdCode);
            pgBInstruction.setName(msBCommand.getCmdName());

            Integer cmdLeng = msBCommand.getCmdLeng();
            String cmdContent = msBCommand.getCmdContent();
            if (cmdLeng == 0 && StrUtil.isEmpty(cmdContent)) { /* 直接指令 */
                pgBInstruction.setType(1);
                pgBInstruction.setContent("");
                pgBInstruction.setIsDisable(msBCommand.getSendFlag() == 1);
                pgBInstruction.setCategory(cmdCodeHeader);
            } else {
                /* 间接指令或数据块 */
                if (cmdLeng == 16 && cmdContent.contains(indirectInstructionSign)) {
                    pgBInstruction.setType(2);
                    pgBInstruction.setContent(cmdContent.substring(18, 26));
                    pgBInstruction.setIsDisable(msBCommand.getSendFlag() == 1);
                    pgBInstruction.setCategory(cmdCodeHeader);
                } else {
                    pgBInstruction.setType(3);
                    pgBInstruction.setContent(cmdContent);
                    pgBInstruction.setIsDisable(msBCommand.getSendFlag() == 1);
                    pgBInstruction.setCategory(cmdCodeHeader);
                }
            }
            pgBInstructionList.add(pgBInstruction);
        });
        pgBInstructionService.saveBatch(pgBInstructionList);
    }

    /**
     * 迁移判读参数规则
     */
    @Test
    public void migrateBParamRule() {
        final Long satelliteId = 2L;
        List<PGOldBParam> pgOldBParams = this.pgOldBParamService.lambdaQuery()
                .eq(PGOldBParam::getSatelliteId, satelliteId)
                .in(PGOldBParam::getWatcherType, Arrays.asList(1, 2, 3, 4))
                .list();
        Map<String, Long> pgNewParamCodeParamIdMap = this.pgBParamService.lambdaQuery().eq(PGBParam::getSatelliteId, satelliteId).list()
                .stream().collect(Collectors.toMap(PGBParam::getParaCode, PGBParam::getId));
        List<PGBParamRule> pgBParamRules = new ArrayList<>();
        pgOldBParams.forEach(pgOldBParam -> {
            String pgOldParamOld = pgOldBParam.getParaCode();
            String pgOldWatcherDesc = pgOldBParam.getWatcherDesc();
            PGBParamRule pgBParamRule = new PGBParamRule();
            Integer ruleType = null;
            String ruleDesc = null;
            switch (pgOldBParam.getWatcherType()) {
                case 1:
                    Double minValue = pgOldBParam.getMinValue();
                    Double maxValue = pgOldBParam.getMaxValue();
                    ruleType = 1;
                    ruleDesc = minValue + "," + maxValue;
                    break;
                case 2: {
                    ruleType = 2;
                    String[] split = pgOldWatcherDesc.split("\\|");
                    ruleDesc = String.join(",", split);
                }
                break;
                case 3: {
                    ruleType = 3;
                    String[] split = pgOldWatcherDesc.split("\\|");
                    ruleDesc = String.join(",", split);
                }
                break;
                case 4:
                    switch (Integer.parseInt(pgOldWatcherDesc)) {
                        case -1: // 随时间递减
                            ruleType = 5;
                            break;
                        case 0: // 随时间不变
                            ruleType = 4;
                            break;
                        case 1: // 随时间递增
                            ruleType = 6;
                            break;
                    }
                    break;
            }
            pgBParamRule.setParamId(pgNewParamCodeParamIdMap.get(pgOldParamOld));
            pgBParamRule.setRuleType(ruleType);
            pgBParamRule.setRuleDesc(ruleDesc);
            pgBParamRule.setSatelliteId(satelliteId);
            pgBParamRule.setStatus(true);
            pgBParamRules.add(pgBParamRule);
        });
        this.pgBParamRuleService.lambdaUpdate().eq(PGBParamRule::getSatelliteId, satelliteId).remove();
        this.pgBParamRuleService.saveBatch(pgBParamRules);
    }
}
