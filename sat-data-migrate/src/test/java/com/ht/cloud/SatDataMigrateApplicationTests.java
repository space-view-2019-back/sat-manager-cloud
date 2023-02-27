package com.ht.cloud;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.text.csv.CsvReadConfig;
import cn.hutool.core.text.csv.CsvReader;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.ThreadUtil;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.File;
import java.io.FileReader;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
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
    private ITDBPackageDataService itdbPackageDataService;

    @Autowired
    private IPGBParamDataService pgParamDataService;

    @Autowired
    private IPGBSatelliteService pgSatelliteService;

    @Autowired
    private IPGBFrameDataService pgFrameDataService;

    @Autowired
    private RocketMQService rocketMQService;

//    @Autowired
//    private IBFixLogService fixLogService;

    @Autowired
    private IRedisService redisService;


    final Long satelliteId = 18L;

    @Test
    public void testInsertFrameData() throws Exception {
        tdFrameDataService.createSTable();
        ThreadUtil.safeSleep(2000);

        BFrameData frameData1 = new BFrameData();
        frameData1.setSatelliteTime(LocalDateTime.now());
        frameData1.setFrameData("1111");
        frameData1.setFrameCount(1);
        frameData1.setDelayFlag(0);
        frameData1.setValidFlag(true);
        frameData1.setInsertTime(LocalDateTime.now());
        frameData1.setTaskId(1L);
        frameData1.setSatelliteId(1L);

        BFrameData frameData2 = new BFrameData();
        frameData2.setSatelliteTime(LocalDateTime.now());
        frameData2.setFrameData("2222");
        frameData2.setFrameCount(1);
        frameData2.setDelayFlag(0);
        frameData2.setValidFlag(true);
        frameData2.setInsertTime(LocalDateTime.now());
        frameData2.setTaskId(2L);
        frameData2.setSatelliteId(2L);

        ArrayList<BFrameData> list = new ArrayList<>();
        list.add(frameData1);
        list.add(frameData2);
        tdFrameDataService.saveBatch(list);
    }

    @Test
    public void testInsertPackageData() throws Exception {
        itdbPackageDataService.createSTable();
        ThreadUtil.safeSleep(2000);

        BPackage pkg1 = new BPackage();
        pkg1.setId(11L);
        pkg1.setSatelliteId(11L);
        BPackageData packageData1 = new BPackageData();
        packageData1.setSatelliteTime(LocalDateTime.now());
        packageData1.setInsertTime(LocalDateTime.now());
        packageData1.setPackageData("1111111111");
        packageData1.setDelayFlag(false);
        packageData1.setValidFlag(false);
        packageData1.setPackageId(11L);
        packageData1.setTaskId(11L);
        packageData1.setSatelliteId(11L);
        packageData1.setBPackage(new BPackage());
        packageData1.setBPackage(pkg1);

        BPackage pkg2 = new BPackage();
        pkg2.setId(12L);
        pkg2.setSatelliteId(12L);
        BPackageData packageData2 = new BPackageData();
        packageData2.setSatelliteTime(LocalDateTime.now());
        packageData2.setInsertTime(LocalDateTime.now());
        packageData2.setPackageData("2222222222");
        packageData2.setDelayFlag(false);
        packageData2.setValidFlag(false);
        packageData2.setPackageId(12L);
        packageData2.setTaskId(12L);
        packageData2.setSatelliteId(12L);
        packageData2.setBPackage(new BPackage());
        packageData2.setBPackage(pkg2);

        ArrayList<BPackageData> list = new ArrayList<>();
        list.add(packageData1);
        list.add(packageData2);
        itdbPackageDataService.saveBatch(list);
    }

    @Test
    public void testInsertParamData() throws Exception {
        tdParamDataService.createSTable();
        ThreadUtil.safeSleep(2000);

        BParamData paramData1 = new BParamData();
        paramData1.setSatelliteTime(LocalDateTime.now());
        paramData1.setInsertTime(LocalDateTime.now());
        paramData1.setRawValue("11");
        paramData1.setParamValue(11.0D);
        paramData1.setParamValueDetail("11");
        paramData1.setDelayFlag(false);
        paramData1.setErrorFlag((short) 0);
        paramData1.setParamId(11L);
        paramData1.setSatelliteId(11L);
        paramData1.setTaskId(0L);

        BParamData paramData2 = new BParamData();
        paramData2.setSatelliteTime(LocalDateTime.now());
        paramData2.setInsertTime(LocalDateTime.now());
        paramData2.setRawValue("22");
        paramData2.setParamValue(22.0D);
        paramData2.setParamValueDetail("22");
        paramData2.setDelayFlag(false);
        paramData2.setErrorFlag((short) 0);
        paramData2.setParamId(12L);
        paramData2.setSatelliteId(12L);
        paramData2.setTaskId(0L);

        ArrayList<BParamData> list = new ArrayList<>();
        list.add(paramData1);
        list.add(paramData2);
        tdParamDataService.saveBatch(list);
    }

    @Test
    public void createSTable() {
        tdFrameDataService.createSTable();
        tdParamDataService.createSTable();
        itdbPackageDataService.createSTable();
//        ThreadUtil.safeSleep(2000);
//        tdFrameDataService.partition();
//        tdParamDataService.partition();
    }

    @Test
    public void dropTdParamDataTables() throws Exception {
        long satelliteId = 15L;
        AtomicLong count = new AtomicLong();

        List<PGBParam> params = pgBParamService.lambdaQuery()
                .eq(PGBParam::getSatelliteId, satelliteId)
                .list();
        CountDownLatch countDownLatch = new CountDownLatch(params.size());
        params.forEach(e -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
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
                    log.info("-->{}", count.incrementAndGet());
                    countDownLatch.countDown();
                }
            });
        });
        countDownLatch.await();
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

//    @Test
//    public void pushFrameData() {
//        List<BSatellite> satelliteList = pgSatelliteService.lambdaQuery().in(BSatellite::getId,Arrays.asList(1L)).list();
//        Map<Long,BSatellite> satelliteMap = satelliteList.stream().collect(Collectors.toMap(BSatellite::getId,e->e));
//        Map<Long,BFixLog> fixLogMap = fixLogService.lambdaQuery().eq(BFixLog::getType,2).list().stream().collect(Collectors.toMap(item->item.getSatelliteId(),e->e));
//        satelliteMap.forEach((satId,satellite)->{
//            AtomicLong emptyCount = new AtomicLong(0);
//            BFixLog fixLog =  fixLogMap.getOrDefault(satId,new BFixLog(satId,"0"));
//            boolean isStart = true;
//            while(isStart){
//                List<BFrameData> frameDataList = pgFrameDataService.lambdaQuery()
//                        .gt(BFrameData::getId,Long.valueOf(fixLog.getFileName()))
//                        .eq(BFrameData::getSatelliteId,satelliteId).orderByAsc(BFrameData::getId).last(SystemGlobalConstant.LAST_1000).list();
//                if(CollectionUtil.isNotEmpty(frameDataList)){
//                    log.info("开始导入 {} 数据,共{}条",satellite.getCnName(),frameDataList.size());
//                    frameDataList.forEach(frameData->{
//                        /*异步推送至MQ进行遥测数据解析,默认三秒超时*/
//                        TcpDataMessage tcpData = new TcpDataMessage(frameData.getSatelliteId(), frameData.getFrameData(),
//                                new TelemetryParseConfig(frameData.getTelemetryPlanId(), frameData.getInsertTime()));
//                        tcpData.getParseConfig().setPushByWebsocket(false);
//                        rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
//                        ThreadUtil.safeSleep(20);
//                        fixLog.setFileName(String.valueOf(frameData.getId()));
//                    });
//                    emptyCount.addAndGet(frameDataList.size());
//                    fixLogService.saveOrUpdate(fixLog);
//                }else{
//                    isStart = false;
//                }
//            }
//            log.info("完成导入 {} 数据,共{}条",satellite.getCnName(),emptyCount.get());
//        });
//    }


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
