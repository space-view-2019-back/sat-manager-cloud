package com.ht.cloud;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.text.csv.CsvReadConfig;
import cn.hutool.core.text.csv.CsvReader;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.creator.DefaultDataSourceCreator;
import com.baomidou.dynamic.datasource.spring.boot.autoconfigure.DataSourceProperty;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.ParamValueTypeEnum;
import com.ht.cloud.enums.ProcIdTypeEnum;
import com.ht.cloud.enums.RawValueTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;
import java.io.File;
import java.io.FileReader;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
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
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private ITDBParamDataService tdParamDataService;

    @Autowired
    private ITDBPackageDataService tdPackageDataService;

    @Autowired
    private IPGBParamDataService pgParamDataService;

    @Autowired
    private IPGBSatelliteService pgSatelliteService;

    @Autowired
    private IPGBFrameDataService pgFrameDataService;

    @Autowired
    private RocketMQService rocketMQService;

    @Autowired
    private IRedisService redisService;

    final Long satelliteId = 18L;

    @Test
    public void createSTable() {
        tdFrameDataService.createSTable();
        tdParamDataService.createSTable();
        tdPackageDataService.createSTable();
    }


    @Test
    public void resetTdTable() {
        List<Integer> satIdList = Arrays.asList(19);
        satIdList.forEach(satId->{
            try {
                resetTdFrameTables(satId.longValue());
                resetTdPackageTables(satId.longValue());
                resetTdParamDataTables(satId.longValue());
            }catch (Exception e){
                log.error("cuowu ",e);
            }
        });
    }

    public void resetTdParamDataTables(long satelliteId) throws Exception {
        AtomicLong count = new AtomicLong();
        List<BParam> paramsList = pgBParamService.lambdaQuery()
                .eq(BParam::getSatelliteId, satelliteId)
                .list();
        paramsList.forEach(e -> {
            try {
                tdParamDataService.dropTable(satelliteId, e.getId());
            } catch (UncategorizedSQLException e1) {
                String cause = e1.getCause().getMessage();
                if (cause.contains("Table does not exist")) {
                    log.info("星{}参数{}不存在！", satelliteId, e.getId());
                }
                e1.printStackTrace();
            } catch (Exception e2) {
                e2.printStackTrace();
            } finally {
                log.info("REMOVE {} -->{}",satelliteId, count.incrementAndGet());
            }
        });
        tdParamDataService.partitionAit(paramsList);
    }

    public void resetTdPackageTables(long satelliteId) throws Exception {
        AtomicLong count = new AtomicLong();
        List<BPackage> packageList = pgBPackageService.lambdaQuery()
                .eq(BPackage::getSatelliteId, satelliteId)
                .list();
        packageList.forEach(e -> {
//            try {
//                tdPackageDataService.dropTable(satelliteId,e.getId());
//            } catch (UncategorizedSQLException e1) {
//                String cause = e1.getCause().getMessage();
//                if (cause.contains("Table does not exist")) {
//                    log.info("星{}参数{}不存在！", satelliteId, e.getId());
//                }
//                e1.printStackTrace();
//            } catch (Exception e2) {
//                e2.printStackTrace();
//            } finally {
//                log.info("REMOVE -->{}", count.incrementAndGet());
//            }
        });
        tdPackageDataService.partition(packageList);
    }


    public void resetTdFrameTables(long satelliteId) throws Exception {
//        tdFrameDataService.dropTable(satelliteId);
        tdFrameDataService.partition(Arrays.asList(satelliteId));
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
            redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA, paramDataJsonListToMigrate.toArray());
        }
        log.info("PG—TD迁移服务：卫星{}迁移数据已迁移完成...", satelliteCnName);
    }

    @Autowired
    private DynamicRoutingDataSource dynamicRoutingDataSource;

    @Autowired
    private DefaultDataSourceCreator dataSourceCreator;

    @Test
    public void migrateAll() {
        Map<Long,String> databaseUrl = new HashMap<>();
        databaseUrl.put(16L,"YT_1_A_T");
        databaseUrl.put(17L,"YT_1_B_T");
        databaseUrl.put(20L,"YT_1_E_T");
        databaseUrl.put(21L,"YT_1_F_T");

        String dataBasesLock = "sqlserver",dataBasesUrl="jdbc:sqlserver://127.0.0.1;databaseName=";
        DataSourceProperty dataSourceProperty = new DataSourceProperty();
        dataSourceProperty.setUsername("sa");
        dataSourceProperty.setPassword("QxsjCloud");
        dataSourceProperty.setDriverClassName("com.microsoft.sqlserver.jdbc.SQLServerDriver");

        databaseUrl.forEach((satelliteId,databases)->{
            clearSatelliteData(satelliteId);
            log.info("开始迁移AIT {}数据至PG@@ {}",databases,satelliteId);
            dataSourceProperty.setUrl(dataBasesUrl+databases);
            DataSource dataSource = dataSourceCreator.createDataSource(dataSourceProperty);
            dynamicRoutingDataSource.addDataSource(dataBasesLock, dataSource);
            List<BPackage> packageList = this.migrateBPackage(satelliteId);
            this.migrateBParam(satelliteId,packageList);
            this.migrateBCurve(satelliteId);
            this.migrateBCurvePoint(satelliteId);
            this.migrateBCommand(satelliteId);
        });

    }

    private void clearSatelliteData(Long satelliteId) {
        log.info("清空 {}数据", satelliteId);
        pgBPackageService.lambdaUpdate().eq(BPackage::getSatelliteId, satelliteId).remove();
        pgBParamService.lambdaUpdate().eq(BParam::getSatelliteId, satelliteId).remove();
        pgBCurveService.lambdaUpdate().eq(BCurve::getSatelliteId, satelliteId).remove();
        pgBCurvePointService.lambdaUpdate().eq(BCurvePoint::getSatelliteId, satelliteId).remove();
        pgBInstructionService.lambdaUpdate().eq(BInstruction::getSatelliteId, satelliteId).remove();
    }

    /**
     * 迁移b_param表数据
     */
    public void migrateBParam(Long satelliteId, List<BPackage> packageList) {
        Map<String, Long> satPkgMap = packageList.stream().collect(Collectors.toMap(BPackage::getPkgCode, BPackage::getId));
        /*  先过滤掉与包无关的数据 */
        List<MSBParam> msParams = msBParamService.list()
                .stream().filter(item -> satPkgMap.containsKey(item.getPkgCode())).collect(Collectors.toList());
        List<BParam> pgParams = pgBParamService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId).list();
        if (CollectionUtil.isEmpty(pgParams)) {
            /* 若PG库中无对应卫星参数，则直接迁移 */
            List<BParam> pgbParamsToSave = new ArrayList<>();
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

                /* 处理ParaUnit */
                String paraUnit = msParam.getParaUnit();
                if (ObjectUtil.isNotNull(paraUnit)) {
                    paraUnit = StrUtil.deleteWhitespace(paraUnit);
                    if (StrUtil.isBlank(paraUnit.replaceAll("-", ""))) {
                        paraUnit = null;
                    }
                }

                BParam tempPGParam = new BParam();
                tempPGParam.setParaCode(paraCode);
                tempPGParam.setParaName(paraName);
                tempPGParam.setParaValueType(ParamValueTypeEnum.getEnumByType(msParam.getParaValueType()));
                tempPGParam.setRawValueType(RawValueTypeEnum.getEnumByType(msParam.getRawValueType()));
                tempPGParam.setParaLen(scheduledByteLen);
                tempPGParam.setParaOffset(offset1);
                tempPGParam.setParaMask(paraMask);
                tempPGParam.setProcId(ProcIdTypeEnum.getEnumByType(msParam.getProcId()));
                tempPGParam.setProcDesc(StrUtil.deleteWhitespace(msParam.getProcDesc()));
                tempPGParam.setUpdateTime(msParam.getUpdateTime());
                tempPGParam.setParaUnit(paraUnit);
                tempPGParam.setMinValue(Double.valueOf(msParam.getMinValue()));
                tempPGParam.setMaxValue(Double.valueOf(msParam.getMaxValue()));
                tempPGParam.setSatelliteId(satelliteId);
                tempPGParam.setPkgId(satPkgMap.get(msParam.getPkgCode()));
                completeBitInfo(tempPGParam);
                pgbParamsToSave.add(tempPGParam);
            });
            pgBParamService.saveBatch(pgbParamsToSave);
        } else {
            /* 若PG库中有对应卫星参数，则保留原参数id迁移 */
            /* 删除pg库中老数据 */
            pgBParamService.lambdaUpdate().eq(BParam::getSatelliteId, satelliteId).remove();
            /* 若PG库中有对应卫星参数，则迁移时不重新生成id，保留pg中原参数id */
            Map<String, Long> pgCodeIdMap = pgParams.stream().collect(Collectors.toMap(BParam::getParaCode, BParam::getId));
            List<BParam> pgbParamsToSave = new ArrayList<>();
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
                BParam tempPGParam = new BParam();
                Long pgOriginId = pgCodeIdMap.get(paraCode);
                if (pgOriginId != null) {
                    tempPGParam.setId(pgOriginId);
                }

                /* 处理ParaUnit */
                String paraUnit = msParam.getParaUnit();
                if (ObjectUtil.isNotNull(paraUnit)) {
                    paraUnit = StrUtil.deleteWhitespace(paraUnit);
                    if (StrUtil.isBlank(paraUnit.replaceAll("-", ""))) {
                        paraUnit = null;
                    }
                }

                tempPGParam.setParaCode(paraCode);
                tempPGParam.setParaName(paraName);
                tempPGParam.setParaValueType(ParamValueTypeEnum.getEnumByType(msParam.getParaValueType()));
                tempPGParam.setRawValueType(RawValueTypeEnum.getEnumByType(msParam.getRawValueType()));
                tempPGParam.setParaLen(scheduledByteLen);
                tempPGParam.setParaOffset(offset1);
                tempPGParam.setParaMask(paraMask);
                tempPGParam.setProcId(ProcIdTypeEnum.getEnumByType(msParam.getProcId()));
                tempPGParam.setProcDesc(StrUtil.deleteWhitespace(msParam.getProcDesc()));
                tempPGParam.setUpdateTime(msParam.getUpdateTime());
                tempPGParam.setParaUnit(paraUnit);
                tempPGParam.setMinValue(Double.valueOf(msParam.getMinValue()));
                tempPGParam.setMaxValue(Double.valueOf(msParam.getMaxValue()));
                tempPGParam.setSatelliteId(satelliteId);
                tempPGParam.setPkgId(satPkgMap.get(msParam.getPkgCode()));
                completeBitInfo(tempPGParam);
                pgbParamsToSave.add(tempPGParam);
            });
            pgBParamService.saveBatch(pgbParamsToSave);
        }
    }


    /**
     * 计算并补全参数位信息
     *
     * @param param 遥测参数配置
     */
    private void completeBitInfo(BParam param) {
        Integer paraOffset = param.getParaOffset();
        Integer paraLen = param.getParaLen();
        if (ObjectUtil.isNull(param.getParaMask())) {
            return;
        }

        String paraMask = param.getParaMask().replace("0x", "");
        if (paraOffset < 0 || paraLen <= 0 || StrUtil.isEmpty(paraMask)) {
            return;
        }

        /* 校验paraMask长度 */
        boolean errorMask = false;
        int rawValueHexLen = param.getParaLen() << 1;
        if (paraMask.length() != rawValueHexLen) {
            errorMask = true;
            paraMask = StrUtil.padPre(paraMask, rawValueHexLen, '0');
        }

        /* 计算位起始与结束地址 */
        int bitStart = paraOffset << 3;
        int bitEnd = paraOffset << 3;

        String markBin = HexUtil.hex2Bin(paraMask);
        bitStart += markBin.indexOf("1");
        bitEnd += (markBin.lastIndexOf("1") + 1);

        param.setBitStart(bitStart);
        param.setBitEnd(bitEnd);
        param.setRawValueHexLen(rawValueHexLen);
        if (errorMask) {
            param.setParaMask("0x" + paraMask);
        }
    }

    /**
     * 迁移曲线表
     */
    public void migrateBCurve(Long satelliteId) {
        /* 移除pg原数据 */
        pgBCurveService.lambdaUpdate().eq(BCurve::getSatelliteId, satelliteId).remove();
        /* 读取MS中的BCurve  */
        List<MSBCurve> msBCurves = msBCurveService.list();
        /* 将曲线表数据入库 */
        List<BCurve> pgBCurveList = new ArrayList<>();
        msBCurves.forEach(msBCurve -> {
            BCurve tempPGBCurve = new BCurve();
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
    public void migrateBCurvePoint(Long satelliteId) {
        /* 移除pg原数据 */
        pgBCurvePointService.lambdaUpdate().eq(BCurvePoint::getSatelliteId, satelliteId).remove();
        /* 读取MS中的BCurvePoint  */
        List<MSBCurvePoint> msBCurvePoints = msBCurvePointService.list();
        /* 将曲线点表数据入库 */
        List<BCurvePoint> pgBCurvePointList = new ArrayList<>();
        msBCurvePoints.forEach(msBCurvePoint -> {
            BCurvePoint tempPGBCurvePoint = new BCurvePoint();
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
    public List<BPackage> migrateBPackage(Long satelliteId) {
        /* 移除pg原数据 */
        pgBPackageService.lambdaUpdate().eq(BPackage::getSatelliteId, satelliteId).remove();
        /* 读取MS中的BPKG  */
        List<MSBPkg> msBPkgs = msBPkgService.list();
        /* 将遥测包数据入库 */
        List<BPackage> pgBPackageList = new ArrayList<>();
        msBPkgs.forEach(msBPkg -> {
            BPackage tempPGBPackage = new BPackage();
            tempPGBPackage.setId(IdUtil.getSnowflake(0, 0).nextId());
            tempPGBPackage.setPkgFlag(msBPkg.getPkgFlag());
            tempPGBPackage.setPkgLen(msBPkg.getPkgLen());
            tempPGBPackage.setPkgDesc(msBPkg.getPkgDesc());
            tempPGBPackage.setUpdateTime(msBPkg.getUpdateTime());
            tempPGBPackage.setPkgCode(msBPkg.getPkgCode());
            tempPGBPackage.setSatelliteId(satelliteId);
            pgBPackageList.add(tempPGBPackage);
        });
        pgBPackageService.saveBatch(pgBPackageList);
        return pgBPackageList;
    }

    /**
     * 迁移指令表
     */
    public void migrateBCommand(Long satelliteId) {
        final String indirectInstructionSign = "20060001"; // 间接指令的标志
        /* 移除pg中原数据 */
        pgBInstructionService.lambdaUpdate().eq(BInstruction::getSatelliteId, satelliteId).remove();
        /* 读取MS中的BCommand */
        List<MSBCommand> msBCommandList = msBCommandService.list();
        List<BInstruction> pgBInstructionList = new ArrayList<>();
        msBCommandList.forEach(msBCommand -> {
            BInstruction BInstruction = new BInstruction();
            BInstruction.setSatelliteId(satelliteId);
            String cmdCode = msBCommand.getCmdCode();
            String cmdCodeHeader = cmdCode.substring(0, 1);
            BInstruction.setCode(cmdCode);
            BInstruction.setName(msBCommand.getCmdName());
            Integer cmdLeng = msBCommand.getCmdLeng();
            String cmdContent = msBCommand.getCmdContent();
            if (cmdLeng == 0 && StrUtil.isEmpty(cmdContent)) { /* 直接指令 */
                BInstruction.setType(InstructionTypeEnum.DIRECT_INSTRUCTION);
                BInstruction.setContent("");
                BInstruction.setIsDisable(msBCommand.getSendFlag() == 1);
                BInstruction.setCategory(cmdCodeHeader);
            } else {
                /* 间接指令或数据块 */
                if (cmdLeng == 16 && cmdContent.contains(indirectInstructionSign)) {
                    BInstruction.setType(InstructionTypeEnum.INDIRECT_INSTRUCTION);
                    BInstruction.setContent(cmdContent.substring(18, 26));
                    BInstruction.setIsDisable(msBCommand.getSendFlag() == 1);
                    BInstruction.setCategory(cmdCodeHeader);
                } else {
                    BInstruction.setType(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK);
                    BInstruction.setContent(cmdContent);
                    BInstruction.setIsDisable(msBCommand.getSendFlag() == 1);
                    BInstruction.setCategory(cmdCodeHeader);
                }
            }
            pgBInstructionList.add(BInstruction);
        });
        pgBInstructionService.saveBatch(pgBInstructionList);
    }

    @Test
    public void fixObsData() {
//        List<BSatellite> satelliteList = pgSatelliteService.list();
//        String frameDataDownloadPath = "C:\\data\\plan_frame_dat\\";
//        Map<Long,String> regexpMap =  satelliteList.stream().filter(item->CollectionUtil.isNotEmpty(item.getTelemetryParseConfigMap())).collect(Collectors.toMap(item->item.getId(),item->item.getTelemetryParseConfig("遥测帧正则", String.class).toString()));
//        Map<Long,BSatellite> satelliteMap =  satelliteList.stream().filter(item->CollectionUtil.isNotEmpty(item.getTelemetryParseConfigMap())).collect(Collectors.toMap(item->item.getId(),item->item));
//        List<File> fileList = Arrays.asList(FileUtil.ls(frameDataDownloadPath));
//        fileList.forEach(file -> {
//            try {
//                int fileCount =  fixLogService.lambdaQuery().eq(BFixLog::getFileName,file.getName()).count();
//                if(fileCount < 1){
//                    //未处理，开始处理
//                    byte[] dataBuf = new byte[4096];
//                    BufferedInputStream inputStream = new BufferedInputStream(new FileInputStream(file));
//                    inputStream.read(dataBuf);
//                    String telemetryData = HexUtil.bytesToHex(dataBuf);
//                    regexpMap.forEach((satId,frameRegex)->{
//                        boolean isSuccessFrame = TelemetryUtil.isSuccessBinFrame(HexUtil.hex2Bin(telemetryData), frameRegex);
//                        if(isSuccessFrame) {
//                            BSatellite satellite =  satelliteMap.get(satId);
//                            BFixLog fixLog =  new BFixLog(satId,LocalDateTime.now(),file.getName());
//                            log.info("【{}】处理文件{}",satellite.getEnName(),file.getName());
//                            fixLogService.save(fixLog);
//                            String binData = HexUtil.bytesToBin(FileUtil.readBytes(file));
//                            List<BFrameData> frameDataList = new ArrayList<>();
//                            RegexUtil.getAll(frameRegex,binData).forEach(item->{
//                                String hexData =  HexUtil.bin2Hex(item);
//                                BFrameData frameData = new BFrameData();
//                                frameData.setTelemetryPlanId(fixLog.getId());
//                                frameData.setSatelliteId(satId);
//                                frameData.setFrameData(hexData);
//                                frameDataList.add(frameData);
//                            });
//                            pgFrameDataService.saveBatch(frameDataList);
//                        }
//                    });
//                }
//            } catch (Exception e) {
//                e.printStackTrace();
//            }
//        });
    }

    @Test
    public void pushFrameData() {
        List<BSatellite> satelliteList = pgSatelliteService.lambdaQuery().in(BSatellite::getId,Arrays.asList(9L,12L,13L)).list();
        Map<Long,BSatellite> satelliteMap = satelliteList.stream().collect(Collectors.toMap(BSatellite::getId,e->e));
//        Map<Long,BFixLog> fixLogMap = fixLogService.lambdaQuery().eq(BFixLog::getType,2).list().stream().collect(Collectors.toMap(item->item.getSatelliteId(),e->e));
        satelliteMap.forEach((satId,satellite)->{
            AtomicLong emptyCount = new AtomicLong(0);
            boolean isStart = true;
            while(isStart){
                List<BFrameData> frameDataList = pgFrameDataService.lambdaQuery()
                        .eq(BFrameData::getSatelliteId,satId)
                        .list();
                if(CollectionUtil.isNotEmpty(frameDataList)){
                    frameDataList.forEach(frameData->{
                        emptyCount.incrementAndGet();
                        /*异步推送至MQ进行遥测数据解析,默认三秒超时*/
//                        TcpDataMessage tcpData = new TcpDataMessage(frameData.getSatelliteId(), frameData.getFrameData(),
//                                new TelemetryParseConfig(frameData.getTaskId(), frameData.getInsertTime()));
//                        tcpData.getParseConfig().setPushByWebsocket(false);
//                        rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
//                        ThreadUtil.safeSleep(20);
//                        log.info("开始导入 {} 数据,共{}条",satellite.getCnName(),emptyCount.get());
//                        fixLog.setFileName(String.valueOf(frameData.getId()));
                    });
//                    fixLogService.saveOrUpdate(fixLog);
                    isStart = false;
                }else{
                    isStart = false;
                }
            }
            log.info("完成导入 {} 数据,共{}条",satellite.getCnName(),emptyCount.get());
        });
    }


    @Test
    public void analysisCvs() throws Exception {
        CsvReadConfig csvReadConfig = new CsvReadConfig();
        csvReadConfig.setSkipEmptyRows(true);
        csvReadConfig.setContainsHeader(true);

        CsvReader reader = new CsvReader(csvReadConfig);
        List<BFrameData> frameDataList =  reader.read(new FileReader(new File("C:\\data\\backupData13.csv")), BFrameData.class);

        frameDataList.forEach(item->{
            System.out.println(item.getId());
        });
    }
}
