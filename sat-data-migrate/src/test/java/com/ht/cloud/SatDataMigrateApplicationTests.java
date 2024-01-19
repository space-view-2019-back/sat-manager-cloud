package com.ht.cloud;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.text.csv.CsvReadConfig;
import cn.hutool.core.text.csv.CsvReader;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.creator.DataSourceProperty;
import com.baomidou.dynamic.datasource.creator.DefaultDataSourceCreator;
import com.ht.cloud.model.bo.*;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.InstructionTypeEnum;
import com.ht.cloud.model.enums.ProcIdTypeEnum;
import com.ht.cloud.model.enums.TelemetryCategoryTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import javax.sql.DataSource;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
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
@ExtendWith(SpringExtension.class)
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
    private ITDBFrameDataService tdBFrameDataService;

    @Autowired
    private IPGBInstructionGroupService pgbInstructionGroupService;

    @Autowired
    private ITDBPackageDataService tdBPackageDataService;

    @Autowired
    private IPGBSatelliteService pgSatelliteService;

    @Autowired
    private IPGBFrameDataService pgFrameDataService;

    public static String TEMPERATURE_LIST = "温度表";

    @Autowired
    private DynamicRoutingDataSource dynamicRoutingDataSource;

    @Autowired
    private DefaultDataSourceCreator dataSourceCreator;
    @Autowired
    private IPGBTemperatureService pgbTemperatureService;

    @Test
    public void resetTDTable() {
        List<Long> satelliteIds = StrUtil.split("1719910148746375169,1719910148746375171,1719910148746375170,1719910148746375168", ",").stream().map(item -> Long.valueOf(item)).collect(Collectors.toList());
        dropTDPackageTable(satelliteIds);
        dropTDFrameTable(satelliteIds);
    }

    public void dropTDPackageTable(List<Long> satelliteIds) {
        pgBPackageService.lambdaQuery()
                .in(BPackage::getSatelliteId, satelliteIds)
                .list()
                .stream()
                .parallel()
                .forEach(pkg -> tdBPackageDataService.dropTables(pkg.getId()));
    }

    @Test
    public void countPackageBySatellite() {
        this.pgSatelliteService
                .lambdaQuery()
                .notIn(BSatellite::getId, 1L, 2L, 3L, 4L, 5L, 6L, 7L, 9L, 12L, 13L, 14L, 15L, 1669533265940807681L, 1669533294965391361L, 1669533018032275457L)
                .orderByAsc(BSatellite::getId)
                .list()
                .forEach(satellite -> {
                    Long satelliteId = satellite.getId();
                    long count = tdBPackageDataService.count(satelliteId);
                    log.info("卫星{}遥测包数量为{}", satelliteId, count);
                });
    }

    public void dropTDFrameTable(List<Long> satelliteIds) {
        satelliteIds.forEach(satelliteId -> {
            tdBFrameDataService.dropTables(satelliteId);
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

    @Test
    public void migrateAll() {
        Map<Long, String> databaseUrl = new HashMap<>();
//        databaseUrl.put(16L, "YT_1_A_T");
//        databaseUrl.put(17L, "YT_1_B_T");
//        databaseUrl.put(20L, "YT_1_E_T");

//        databaseUrl.put(1719909060907421696L, "YT04_" + "040" + "1" + "D_T");
//        databaseUrl.put(1719909060907421697L, "YT04_" + "040" + "2" + "D_T");
//        databaseUrl.put(1719909060907421698L, "YT04_" + "040" + "3" + "D_T");
//        databaseUrl.put(1719909060907421699L, "YT04_" + "040" + "4" + "D_T");
//        databaseUrl.put(1719910148746375168L, "YT05_" + "050" + "1" + "D_T");
//        databaseUrl.put(1719910148746375169L, "YT05_" + "050" + "2" + "D_T");
//        databaseUrl.put(1719910148746375170L, "YT05_" + "050" + "3" + "D_T");
//        databaseUrl.put(1719910148746375171L, "YT05_" + "050" + "4" + "D_T");
//        databaseUrl.put(1719910407815847936L, "YT06_" + "060" + "1" + "D_T");
//        databaseUrl.put(1719910407815847937L, "YT06_" + "060" + "2" + "D_T");
//        databaseUrl.put(1719910407815847938L, "YT06_" + "060" + "3" + "D_T");
//        databaseUrl.put(1719910407820042240L, "YT06_" + "060" + "4" + "D_T");
        databaseUrl.put(1719910407820042261L, "DFHY_T");

        String dataBasesLock = "sqlserver", dataBasesUrl = "jdbc:sqlserver://127.0.0.1;databaseName=";
        DataSourceProperty dataSourceProperty = new DataSourceProperty();
        dataSourceProperty.setUsername("sa");
        dataSourceProperty.setPassword("QxsjCloud");
        dataSourceProperty.setDriverClassName("com.microsoft.sqlserver.jdbc.SQLServerDriver");

        databaseUrl.forEach((satelliteId, databases) -> {
            BSatellite satellite = this.pgSatelliteService.getById(satelliteId);
//            clearSatelliteData(satelliteId);
            log.info("开始迁移AIT {}数据至PG@@ {}", databases, satelliteId);
            dataSourceProperty.setUrl(dataBasesUrl + databases);
            DataSource dataSource = dataSourceCreator.createDataSource(dataSourceProperty);
            dynamicRoutingDataSource.addDataSource(dataBasesLock, dataSource);
            List<BPackage> packageList = this.migrateBPackage(satelliteId);
            this.migrateBParam(satelliteId, packageList, satellite.getFrameType());
            this.migrateBCurve(satelliteId);
            this.migrateBCurvePoint(satelliteId);
            this.migrateBCommand(satelliteId);
            log.info("======================【{}】迁移完成================", databases);
        });

    }

    /**
     * 计算并补全参数位信息
     *
     * @param param 遥测参数配置
     */
    private void fixParaMask(BParam param) {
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
//        pgBInstructionService.lambdaUpdate().eq(BInstruction::getSatelliteId, satelliteId).remove();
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
        //预分组,并移除就数据
        pgbInstructionGroupService.lambdaUpdate().eq(BInstructionGroup::getSatelliteId, satelliteId).remove();
        Map<String, List<BInstruction>> satInsGroupMap = pgBInstructionList.stream().collect(Collectors.groupingBy(BInstruction::getCategory));
        List<BInstructionGroup> addGroupList = new ArrayList<>();
        satInsGroupMap.forEach((category, groupIns) -> {
            BInstructionGroup instructionGroup = new BInstructionGroup();
            String[] catInfos = category.split("_");
            instructionGroup.setCode(catInfos[0]);
            if (catInfos.length > 1) {
                instructionGroup.setName(catInfos[1]);
            }
            instructionGroup.setSatelliteId(satelliteId);
            instructionGroup.setDescription("系统根据AIT数据库，自动添加");
            instructionGroup.setCreateUserId(0L);
            instructionGroup.setCreateTime(LocalDateTime.now());
            instructionGroup.setId(IdUtil.getSnowflakeNextId());
            groupIns.forEach(instruction -> {
                instruction.setGroupId(instructionGroup.getId());
            });
            addGroupList.add(instructionGroup);
        });
        pgbInstructionGroupService.saveBatch(addGroupList);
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
//                    String telemetryData = ByteUtil.toHex(dataBuf);
//                    regexpMap.forEach((satId,frameRegex)->{
//                        boolean isSuccessFrame = TelemetryUtil.isSuccessBinFrame(HexUtil.hex2Bin(telemetryData), frameRegex);
//                        if(isSuccessFrame) {
//                            BSatellite satellite =  satelliteMap.get(satId);
//                            BFixLog fixLog =  new BFixLog(satId,LocalDateTime.now(),file.getName());
//                            log.info("【{}】处理文件{}",satellite.getEnName(),file.getName());
//                            fixLogService.save(fixLog);
//                            String binData = ByteUtil.toBin(FileUtil.readBytes(file));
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
        List<BSatellite> satelliteList = pgSatelliteService.lambdaQuery().in(BSatellite::getId, Arrays.asList(9L, 12L, 13L)).list();
        Map<Long, BSatellite> satelliteMap = satelliteList.stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
//        Map<Long,BFixLog> fixLogMap = fixLogService.lambdaQuery().eq(BFixLog::getType,2).list().stream().collect(Collectors.toMap(item->item.getSatelliteId(),e->e));
        satelliteMap.forEach((satId, satellite) -> {
            AtomicLong emptyCount = new AtomicLong(0);
            boolean isStart = true;
            while (isStart) {
                List<BFrameData> frameDataList = pgFrameDataService.lambdaQuery()
                        .eq(BFrameData::getSatelliteId, satId)
                        .list();
                if (CollectionUtil.isNotEmpty(frameDataList)) {
                    frameDataList.forEach(frameData -> {
                        emptyCount.incrementAndGet();
                        /*异步推送至MQ进行遥测数据解析,默认三秒超时*/
//                        TelemetryFrameDataMessage tcpData = new TelemetryFrameDataMessage(frameData.getSatelliteId(), frameData.getFrameData(),
//                                new TelemetryParseConfig(frameData.getTaskId(), frameData.getInsertTime()));
//                        tcpData.getParseConfig().setPushByWebsocket(false);
//                        rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
//                        ThreadUtil.safeSleep(20);
//                        log.info("开始导入 {} 数据,共{}条",satellite.getCnName(),emptyCount.get());
//                        fixLog.setFileName(String.valueOf(frameData.getId()));
                    });
//                    fixLogService.saveOrUpdate(fixLog);
                    isStart = false;
                } else {
                    isStart = false;
                }
            }
            log.info("完成导入 {} 数据,共{}条", satellite.getCnName(), emptyCount.get());
        });
    }


    @Test
    public void analysisCvs() throws Exception {
        CsvReadConfig csvReadConfig = new CsvReadConfig();
        csvReadConfig.setSkipEmptyRows(true);
        csvReadConfig.setContainsHeader(true);
        CsvReader reader = new CsvReader(csvReadConfig);
        List<BFrameData> frameDataList = reader.read(new FileReader(new File("C:\\data\\backupData13.csv")), BFrameData.class);
        frameDataList.forEach(item -> {
            System.out.println(item.getId());
        });
    }


    public static String PARAM_LIST = "参数表";
    public static String PACKAGE_LIST = "包配置表";
    public static String CURVE_LIST = "曲线表";
    public static String CURVE_POINT_LIST = "曲线点表";

    /**
     * 迁移b_param表数据
     */
    public void migrateBParam(Long satelliteId, List<BPackage> packageList, BSatellite.FrameTypeEnum frameType) {
        Map<String, Long> satPkgMap = packageList.stream()
                .collect(Collectors.toMap(BPackage::getPkgCode, BPackage::getId));
        /*  先过滤掉与包无关的数据 */
        List<MSBParam> msParams = msBParamService.list()
                .stream()
                .filter(item -> satPkgMap.containsKey(item.getPkgCode()))
                .collect(Collectors.toList());
        List<BParam> pgParams = pgBParamService.lambdaQuery()
                .eq(BParam::getSatelliteId, satelliteId)
                .list();

        Map<String, Long> pgCodeIdMap = null;
        if (CollectionUtil.isNotEmpty(pgParams)) {
            /* 若PG库中有对应卫星参数，则保留原参数id迁移 */
            // 删除pg库中老数据
            pgBParamService.lambdaUpdate()
                    .eq(BParam::getSatelliteId, satelliteId)
                    .remove();
            // 若PG库中有对应卫星参数，则迁移时不重新生成id，保留pg中原参数id
            pgCodeIdMap = pgParams.stream()
                    .collect(Collectors.toMap(BParam::getParaCode, BParam::getId));
        }

        List<BParam> pgbParamsToSave = new ArrayList<>();
        for (MSBParam msParam : msParams) {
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
            //规避特殊字符
            String paraMask = msParam.getParaMask().replaceAll("[^0-9F]", StrUtil.EMPTY);
            String paraName = msParam.getParaName();
            if (actualByteLen != scheduledByteLen) {
                log.error("参数{}__{}，offset与paraLen不符,offset：{}、{}、{}、{},paraLen：{}，已将paraLen校准为{}", paraCode, paraName, offset1, offset2, offset3, offset4, scheduledByteLen, actualByteLen);
                scheduledByteLen = actualByteLen;
            }
            String tempParaMask = paraMask.replaceAll("0x", "").replaceAll(StrUtil.SPACE, StrUtil.EMPTY);
            if (tempParaMask.length() >> 1 != actualByteLen) {
                log.error("参数{}__{},paraMask与校准后paraLen仍不符，paramMask：{}，paraLen：{}", paraCode, paraName, paraMask, scheduledByteLen);
            }

            BParam tempPGParam = new BParam();
            if (pgCodeIdMap != null) {
                Long pgOriginId = pgCodeIdMap.get(paraCode);
                if (pgOriginId != null) {
                    tempPGParam.setId(pgOriginId);
                }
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
            tempPGParam.setParaLen(scheduledByteLen);
            if (frameType == BSatellite.FrameTypeEnum.REGULAR) {
                tempPGParam.setParaOffset(offset1);
            } else if (frameType == BSatellite.FrameTypeEnum.ALNES) {
                // AIT基础库解析包时会包含6字节星时，所以所有参数都加了6字节，这里减去
                tempPGParam.setParaOffset(offset1 - 6);
            }
            try {
                tempPGParam.setParaMask(paraMask);
            } catch (Exception e) {
                log.info(tempPGParam.getParaCode() + " 解析错误", e);
                tempPGParam.setParaMask(paraMask);
            }

            tempPGParam.setProcId(ProcIdTypeEnum.getEnumByType(msParam.getProcId()));
            tempPGParam.setProcDesc(StrUtil.deleteWhitespace(msParam.getProcDesc()));
            tempPGParam.setUpdateTime(msParam.getUpdateTime());
            tempPGParam.setParaUnit(paraUnit);
            tempPGParam.setMinValue(Double.valueOf(msParam.getMinValue()));
            tempPGParam.setMaxValue(Double.valueOf(msParam.getMaxValue()));
            tempPGParam.setSatelliteId(satelliteId);
            tempPGParam.setPkgId(satPkgMap.get(msParam.getPkgCode()));
            fixParaMask(tempPGParam);
            pgbParamsToSave.add(tempPGParam);
        }
        pgBParamService.saveBatch(pgbParamsToSave);
    }

    @Test
    public void excelParamInitAnalysis() {
        String filePath = "E:\\test_data\\frame\\地面站\\sam-excel";
        for (File excelFile : FileUtil.ls(filePath)) {
//            excelParamInitAnalysis(excelFile);
            updateParamConfig(excelFile);
        }
    }

    @Test
    public void paramCopy() {
        String filePath = "E:\\test_data\\frame\\地面站\\sam-excel\\fix\\天目星座(19)_遥测_YGDR_20231226_5218.xlsx";
//        paramCopy(new File(filePath),Arrays.asList("YA","YB","YC","YD"),null);
//        paramCopy(new File(filePath),Arrays.asList("YA","YB","YC","YD"),1719910407815847937L);
//        paramCopy(new File(filePath),Arrays.asList("YA","YB","YC","YD"),1719910407815847938L);
//        paramCopy(new File(filePath),Arrays.asList("YA","YB","YC","YD"),1719910407820042240L);

//        fixParamCopy(new File(filePath),Arrays.asList("YA","YB","YC","YD"),null);
        fixParamCopy(new File(filePath), Arrays.asList("YA", "YB", "YC", "YD"), 1719910407815847937L);
        fixParamCopy(new File(filePath), Arrays.asList("YA", "YB", "YC", "YD"), 1719910407815847938L);
        fixParamCopy(new File(filePath), Arrays.asList("YA", "YB", "YC", "YD"), 1719910407820042240L);
    }

    private void fixParamCopy(File excelFile, List<String> pkgCods, Long tarSatelliteId) {
        String sateName = excelFile.getName().split(cn.hutool.core.util.StrUtil.UNDERLINE)[0];
        BSatellite satellite = pgSatelliteService.lambdaQuery().eq(BSatellite::getCnName, sateName).one();
        if (ObjectUtil.isNull(satellite)) {
            log.error("卫星标识不存在 {}", sateName);
            return;
        }
        // 创建ExcelReader对象
        ExcelReader reader = ExcelUtil.getReader(excelFile);
        log.info("开始解析一体化 Excel {}", sateName);

        List<BPackage> packageInfoList = readerSheetData(reader, PACKAGE_LIST, BPackage.class).stream().filter(item -> pkgCods.contains(item.getPkgCode())).collect(Collectors.toList());
        Map<Long, BPackage> filterPackageMap = packageInfoList.stream().collect(Collectors.toMap(BPackage::getId, e -> e));

        List<BParam> paramInfoList = readerSheetData(reader, PARAM_LIST, BParam.class).stream().filter(item -> filterPackageMap.containsKey(item.getPkgId())).collect(Collectors.toList());

        paramInfoList.forEach(item -> {
            item.setParaCode("(B)" + item.getParaCode());
            item.setParaName(item.getParaName() + "(备)");
        });

        Map<String, BParam> curveParamMap = paramInfoList.stream().filter(item -> item.getProcType() == ProcIdTypeEnum.CURVE.getType()).collect(Collectors.toMap(BParam::getProcDesc, e -> e));
//        List<BCurve> curveInfos = readerSheetData(reader, CURVE_LIST, BCurve.class).stream().filter(item-> curveParamMap.containsKey(item.getCode())).collect(Collectors.toList());
//        Map<String,BCurve> curvePointMap = curveInfos.stream().collect(Collectors.toMap(BCurve::getId,e->e));
//        List<BCurvePoint> curvePointInfoList = readerSheetData(reader, CURVE_POINT_LIST, BCurvePoint.class).stream().filter(item-> curvePointMap.containsKey(item.getCurveId())).collect(Collectors.toList());

        //由于没有存参数，所以可以清除掉重新
        Long satelliteId = ObjectUtil.isNull(tarSatelliteId) ? satellite.getId() : tarSatelliteId;
        sateName = pgSatelliteService.getById(satelliteId).getCnName();

        Map<String, BPackage> packageMap = pgBPackageService.lambdaQuery().eq(BPackage::getSatelliteId, satelliteId)
                .in(BPackage::getPkgCode, pkgCods)
                .list().stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

        Map<String, BParam> paramMap = pgBParamService.lambdaQuery()
                .eq(BParam::getSatelliteId, satelliteId)
                .in(BParam::getPkgId, packageMap.values().stream().map(item -> item.getId()).collect(Collectors.toSet()))
                .like(BParam::getParaCode, "(B)").list().stream()
                .collect(Collectors.toMap(BParam::fixGroup, e -> e));

        paramInfoList.forEach(item -> {
            item.setProcId(ProcIdTypeEnum.getEnumByType(item.getProcType()));
            BParam bParam = paramMap.get(item.fixGroup());
            if (ObjectUtil.isNull(bParam)) {
                System.out.println(111111111);
            }
            item.setId(bParam.getId());
            item.setSatelliteId(satelliteId);
            item.setPkgId(bParam.getPkgId());
            item.setCategoryType(TelemetryCategoryTypeEnum.TELEMETRY);
        });
        pgBParamService.updateBatchById(paramInfoList);
//        pgBPackageService.saveOrUpdateBatch(packageInfoList);
//        if (CollectionUtil.isNotEmpty(removePkgList)) {
//            pgBPackageService.lambdaUpdate().in(BPackage::getId, packageInfoList).remove();
//        }
//        log.info("{} 参数保存 {} 条", sateName, packageInfoList.size());
//
//        pgBParamService.saveBatch(paramInfoList);
//        log.info("{} 参数保存 {} 条", sateName, paramInfoList.size());
////
//        pgBCurveService.saveBatch(curveInfos);
//        log.info("{} 曲线表 {} 条", sateName, curveInfos.size());
////
//        pgBCurvePointService.saveBatch(curvePointInfoList);
//        log.info("{} 曲线点 {} 条", sateName, curvePointInfoList.size());

        log.info("{} 卫星ID {} ", sateName, satelliteId);
    }


    private void paramCopy(File excelFile, List<String> pkgCods, Long tarSatelliteId) {
        String sateName = excelFile.getName().split(cn.hutool.core.util.StrUtil.UNDERLINE)[0];
        BSatellite satellite = pgSatelliteService.lambdaQuery().eq(BSatellite::getCnName, sateName).one();
        if (ObjectUtil.isNull(satellite)) {
            log.error("卫星标识不存在 {}", sateName);
            return;
        }
        // 创建ExcelReader对象
        ExcelReader reader = ExcelUtil.getReader(excelFile);
        log.info("开始解析一体化 Excel {}", sateName);

        List<BPackage> packageInfoList = readerSheetData(reader, PACKAGE_LIST, BPackage.class).stream().filter(item -> pkgCods.contains(item.getPkgCode())).collect(Collectors.toList());
        Map<Long, BPackage> filterPackageMap = packageInfoList.stream().collect(Collectors.toMap(BPackage::getId, e -> e));

        List<BParam> paramInfoList = readerSheetData(reader, PARAM_LIST, BParam.class).stream().filter(item -> filterPackageMap.containsKey(item.getPkgId())).collect(Collectors.toList());

        paramInfoList.forEach(item -> {
            item.setParaCode(item.getParaCode() + "(B)");
            item.setParaName(item.getParaName() + "(备)");
        });

        Map<String, BParam> curveParamMap = paramInfoList.stream().filter(item -> item.getProcType() == ProcIdTypeEnum.CURVE.getType()).collect(Collectors.toMap(BParam::getProcDesc, e -> e));

        List<BCurve> curveInfos = readerSheetData(reader, CURVE_LIST, BCurve.class).stream().filter(item -> curveParamMap.containsKey(item.getCode())).collect(Collectors.toList());
        Map<String, BCurve> curvePointMap = curveInfos.stream().collect(Collectors.toMap(BCurve::getId, e -> e));

        List<BCurvePoint> curvePointInfoList = readerSheetData(reader, CURVE_POINT_LIST, BCurvePoint.class).stream().filter(item -> curvePointMap.containsKey(item.getCurveId())).collect(Collectors.toList());

//        Map<String,BParam> paramMap =  pgBParamService.lambdaQuery().eq(BParam::getSatelliteId,satellite.getId()).list().stream().collect(Collectors.toMap(BParam::getParaCode,e->e));

        paramInfoList.forEach(item -> {
            if (ObjectUtil.isNull(item.getProcId())) {
                item.setProcId(ProcIdTypeEnum.getEnumByType(item.getProcType()));
            }
//            BParam bParam = paramMap.get(item.getParaCode());
//            item.setId(bParam.getId());
        });


//        log.info("{} 角色授权重置",sateName);
//        pgBParamService.dropRoleParam(satelliteId);
//
//        log.info("{} 用户授权重置",sateName);
//        pgBParamService.dropUserParam(satelliteId);
//
//        pgBParamService.lambdaUpdate().eq(BParam::getSatelliteId, satelliteId).remove();
//        log.info("{} 参数重置",sateName);
//
//        pgBCurveService.lambdaUpdate().eq(BCurve::getSatelliteId, satelliteId).remove();
//        log.info("{} 曲线表 重置",sateName);
//
//        pgBCurvePointService.lambdaUpdate().eq(BCurvePoint::getSatelliteId, satelliteId).remove();
//        log.info("{} 曲线点 重置",sateName);

        //由于没有存参数，所以可以清除掉重新
        Long satelliteId = ObjectUtil.isNull(tarSatelliteId) ? satellite.getId() : tarSatelliteId;
        sateName = pgSatelliteService.getById(satelliteId).getCnName();

        Map<String, BPackage> packageMap = pgBPackageService.lambdaQuery().eq(BPackage::getSatelliteId, satelliteId)
                .in(BPackage::getPkgCode, pkgCods)
                .list().stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

        log.info("数据库包ID ");
        packageMap.values().forEach(item -> {
            System.out.print(item.getId() + ",");
        });

        Map<String, BPackage> srcPackageMap = packageInfoList.stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));
        List<BPackage> updatePackage = new ArrayList<>();
        List<Long> removePkgList = new ArrayList<>();
        Map<Long, Long> pkgIdMap = new HashMap<>();
        //一体化会保存对应的代号，存了包，只能按原ID不动，然后再做处理
        packageMap.forEach((pkgCode, pkgInfo) -> {
            BPackage srcPkg = srcPackageMap.get(pkgCode);
            if (ObjectUtil.isNotNull(srcPkg)) {
                //修改,保障ID一致
                pkgIdMap.put(srcPkg.getId(), pkgInfo.getId());
                srcPkg.setId(pkgInfo.getId());
                updatePackage.add(srcPkg);
            } else {
                //删除
                removePkgList.add(pkgInfo.getId());
            }
        });

        srcPackageMap.forEach((pkgCode, pkgInfo) -> {
            pkgInfo.setSatelliteId(satelliteId);
            BPackage srcPkg = packageMap.get(pkgCode);
            if (ObjectUtil.isNull(srcPkg)) {
                //新增
                updatePackage.add(pkgInfo);
                pkgIdMap.put(pkgInfo.getId(), pkgInfo.getId());
            }
        });

        paramInfoList.forEach(item -> {
            item.setSatelliteId(satelliteId);
            item.setIsCompareWithPrevious(Boolean.TRUE);
            item.setPkgId(pkgIdMap.get(item.getPkgId()));
            item.setCategoryType(TelemetryCategoryTypeEnum.TELEMETRY);
        });

        curveInfos.forEach(item -> {
            item.setSatelliteId(satelliteId);
        });
        curvePointInfoList.forEach(item -> {
            item.setSatelliteId(satelliteId);
        });
//        pgBPackageService.saveOrUpdateBatch(packageInfoList);
//        if (CollectionUtil.isNotEmpty(removePkgList)) {
//            pgBPackageService.lambdaUpdate().in(BPackage::getId, packageInfoList).remove();
//        }
//        log.info("{} 参数保存 {} 条", sateName, packageInfoList.size());
//
        pgBParamService.saveBatch(paramInfoList);
        log.info("{} 参数保存 {} 条", sateName, paramInfoList.size());
//
        pgBCurveService.saveBatch(curveInfos);
        log.info("{} 曲线表 {} 条", sateName, curveInfos.size());
//
        pgBCurvePointService.saveBatch(curvePointInfoList);
        log.info("{} 曲线点 {} 条", sateName, curvePointInfoList.size());
        log.info("卫星ID {} ", satelliteId);
    }


    private void excelParamInitAnalysis(File excelFile) {
        String sateName = excelFile.getName().split(cn.hutool.core.util.StrUtil.UNDERLINE)[0];
        BSatellite satellite = pgSatelliteService.lambdaQuery().eq(BSatellite::getCnName, sateName).one();
        if (ObjectUtil.isNull(satellite)) {
            log.error("卫星标识不存在 {}", sateName);
            return;
        }
        // 创建ExcelReader对象
        ExcelReader reader = ExcelUtil.getReader(excelFile);
        log.info("开始解析一体化 Excel {}", sateName);
        List<BCurve> curveInfos = readerSheetData(reader, CURVE_LIST, BCurve.class);
        List<BCurvePoint> curvePointInfoList = readerSheetData(reader, CURVE_POINT_LIST, BCurvePoint.class);
        List<BParam> paramInfoList = readerSheetData(reader, PARAM_LIST, BParam.class);
        List<BPackage> packageInfoList = readerSheetData(reader, PACKAGE_LIST, BPackage.class);
        List<BTemperature> temperatureList = readerSheetData(reader, TEMPERATURE_LIST, BTemperature.class);
        Map<String, BParam> paramMap = pgBParamService.lambdaQuery().eq(BParam::getSatelliteId, satellite.getId()).list().stream().collect(Collectors.toMap(BParam::getParaCode, e -> e));

        paramInfoList.forEach(item -> {
            if (ObjectUtil.isNull(item.getProcId())) {
                item.setProcId(ProcIdTypeEnum.getEnumByType(item.getProcType()));
            }
            BParam bParam = paramMap.get(item.getParaCode());
            item.setId(bParam.getId());
        });

        //由于没有存参数，所以可以清除掉重新
        Long satelliteId = satellite.getId();

        log.info("{} 角色授权重置", sateName);
        pgBParamService.dropRoleParam(satelliteId);

        log.info("{} 用户授权重置", sateName);
        pgBParamService.dropUserParam(satelliteId);

        pgBParamService.lambdaUpdate().eq(BParam::getSatelliteId, satelliteId).remove();
        log.info("{} 参数重置", sateName);

        pgBCurveService.lambdaUpdate().eq(BCurve::getSatelliteId, satelliteId).remove();
        log.info("{} 曲线表 重置", sateName);

        pgBCurvePointService.lambdaUpdate().eq(BCurvePoint::getSatelliteId, satelliteId).remove();
        log.info("{} 曲线点 重置", sateName);

        Map<String, BPackage> packageMap = pgBPackageService.lambdaQuery().eq(BPackage::getSatelliteId, satelliteId).list().stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

        Map<String, BPackage> srcPackageMap = packageInfoList.stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

        List<BPackage> updatePackage = new ArrayList<>();
        List<Long> removePkgList = new ArrayList<>();
        Map<Long, Long> pkgIdMap = new HashMap<>();
        //一体化会保存对应的代号，存了包，只能按原ID不动，然后再做处理
        packageMap.forEach((pkgCode, pkgInfo) -> {
            BPackage srcPkg = srcPackageMap.get(pkgCode);
            if (ObjectUtil.isNotNull(srcPkg)) {
                //修改,保障ID一致
                pkgIdMap.put(srcPkg.getId(), pkgInfo.getId());
                srcPkg.setId(pkgInfo.getId());
                updatePackage.add(srcPkg);
            } else {
                //删除
                removePkgList.add(pkgInfo.getId());
            }
        });

        srcPackageMap.forEach((pkgCode, pkgInfo) -> {
            pkgInfo.setSatelliteId(satelliteId);
            BPackage srcPkg = packageMap.get(pkgCode);
            if (ObjectUtil.isNull(srcPkg)) {
                //新增
                updatePackage.add(pkgInfo);
                pkgIdMap.put(pkgInfo.getId(), pkgInfo.getId());
            }
        });

        paramInfoList.forEach(item -> {
            item.setSatelliteId(satelliteId);
            item.setIsCompareWithPrevious(Boolean.TRUE);
            item.setPkgId(pkgIdMap.get(item.getPkgId()));
            item.setCategoryType(TelemetryCategoryTypeEnum.TELEMETRY);
        });

        curveInfos.forEach(item -> {
            item.setSatelliteId(satelliteId);
        });

        temperatureList.forEach(item -> {
            item.setSatelliteId(satelliteId);
        });

        curvePointInfoList.forEach(item -> {
            item.setSatelliteId(satelliteId);
        });
        pgBPackageService.saveOrUpdateBatch(packageInfoList);
        if (CollectionUtil.isNotEmpty(removePkgList)) {
            pgBPackageService.lambdaUpdate().in(BPackage::getId, packageInfoList).remove();
        }
        log.info("{} 参数保存 {} 条", sateName, packageInfoList.size());

        pgBParamService.saveBatch(paramInfoList);
        log.info("{} 参数保存 {} 条", sateName, paramInfoList.size());

        pgBCurveService.saveBatch(curveInfos);
        log.info("{} 曲线表 {} 条", sateName, curveInfos.size());

        pgBCurvePointService.saveBatch(curvePointInfoList);
        log.info("{} 曲线点 {} 条", sateName, curvePointInfoList.size());

        if (CollectionUtil.isNotEmpty(temperatureList)) {
            pgbTemperatureService.saveBatch(temperatureList);
            log.info("{} 温度 {} 条", sateName, temperatureList.size());
        }
    }


    /**
     * 参数修复
     *
     * @param excelFile
     */
    private void updateParamConfig(File excelFile) {
        String sateName = excelFile.getName().split(cn.hutool.core.util.StrUtil.UNDERLINE)[0];
        BSatellite satellite = pgSatelliteService.lambdaQuery().eq(BSatellite::getCnName, sateName).one();
        if (ObjectUtil.isNull(satellite)) {
            log.error("卫星标识不存在 {}", sateName);
            return;
        }
        // 创建ExcelReader对象
        ExcelReader reader = ExcelUtil.getReader(excelFile);
        log.info("开始解析一体化 Excel {},进行参数修复", sateName);

        List<BCurve> curveInfos = readerSheetData(reader, CURVE_LIST, BCurve.class);
        List<BCurvePoint> curvePointInfoList = readerSheetData(reader, CURVE_POINT_LIST, BCurvePoint.class);
        List<BParam> paramInfoList = readerSheetData(reader, PARAM_LIST, BParam.class);
        List<BPackage> packageInfoList = readerSheetData(reader, PACKAGE_LIST, BPackage.class);
        List<BTemperature> temperatureList = readerSheetData(reader, TEMPERATURE_LIST, BTemperature.class);

        //不处理备份数据
        Map<String, BParam> paramMap = pgBParamService.lambdaQuery()
                .eq(BParam::getSatelliteId, satellite.getId())
                .notLike(BParam::getParaCode, "(B)")
                .list().stream().collect(Collectors.toMap(BParam::getParaCode, e -> e));

        paramInfoList.forEach(item -> {
            item.setProcId(ProcIdTypeEnum.getEnumByType(item.getProcType()));
            if (ObjectUtil.isNull(item.getProcId())) {
                throw new RuntimeException("！！！！！！！！getProcId 为空！！！！！！！！！");
            }
            BParam bParam = paramMap.get(item.getParaCode());
            item.setId(bParam.getId());
        });

        Long satelliteId = satellite.getId();

        pgBCurveService.lambdaUpdate().eq(BCurve::getSatelliteId, satelliteId).remove();
        log.info("{} 曲线表 重置", sateName);

        pgBCurvePointService.lambdaUpdate().eq(BCurvePoint::getSatelliteId, satelliteId).remove();
        log.info("{} 曲线点 重置", sateName);

        pgbTemperatureService.lambdaUpdate().eq(BTemperature::getSatelliteId, satelliteId).remove();
        log.info("{} 温度表 重置", sateName);

        Map<String, BPackage> packageMap = pgBPackageService.lambdaQuery().eq(BPackage::getSatelliteId, satelliteId).list().stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));
        Map<String, BPackage> srcPackageMap = packageInfoList.stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

        Map<Long, Long> pkgIdMap = new HashMap<>();
        ////确定包是否都在
        packageMap.forEach((pkgCode, pkgInfo) -> {
            BPackage srcPkg = srcPackageMap.get(pkgCode);
            if (ObjectUtil.isNotNull(srcPkg)) {
                //修改,保障ID一致
                pkgIdMap.put(srcPkg.getId(), pkgInfo.getId());
            } else {
                //缺失
                throw new RuntimeException("！！！！！！！！！！存在包改动！！！！！！！！！");
            }
        });

        paramInfoList.forEach(item -> {
            item.setSatelliteId(satelliteId);
            item.setIsCompareWithPrevious(Boolean.TRUE);
            item.setPkgId(pkgIdMap.get(item.getPkgId()));
            item.setCategoryType(TelemetryCategoryTypeEnum.TELEMETRY);
        });

        curveInfos.forEach(item -> {
            item.setSatelliteId(satelliteId);
        });

        temperatureList.forEach(item -> {
            item.setSatelliteId(satelliteId);
        });

        curvePointInfoList.forEach(item -> {
            item.setSatelliteId(satelliteId);
        });

        pgBParamService.updateBatchById(paramInfoList);
        log.info("{} 参数保存 {} 条", sateName, paramInfoList.size());

        pgBCurveService.saveBatch(curveInfos);
        log.info("{} 曲线表 {} 条", sateName, curveInfos.size());

        pgBCurvePointService.saveBatch(curvePointInfoList);
        log.info("{} 曲线点 {} 条", sateName, curvePointInfoList.size());

        if (CollectionUtil.isNotEmpty(temperatureList)) {
            pgbTemperatureService.saveBatch(temperatureList);
            log.info("{} 温度 {} 条", sateName, temperatureList.size());
        }

    }

    private static <T> List<T> readerSheetData(ExcelReader reader, String sheetName, Class<T> cls) {
        reader.setSheet(sheetName);
        return reader.readAll(cls);
    }

    /**
     * 运管系统导出excel
     */
    @Test
    public void exportParamAnalysis() {
        /* 双方卫星中文名称必须一致  */
        String outPath = "E:\\test_data\\paramExcel\\";
        Map<Long, String> databaseUrl = new HashMap<>();
//        databaseUrl.put(1719910407820042261L, "YT04_" + "040" + "1" + "D_T");
//        databaseUrl.put(1719909060907421697L, "YT04_" + "040" + "2" + "D_T");
//        databaseUrl.put(1719909060907421698L, "YT04_" + "040" + "3" + "D_T");
//        databaseUrl.put(1719909060907421699L, "YT04_" + "040" + "4" + "D_T");
//        databaseUrl.put(1719910148746375168L, "YT05_" + "050" + "1" + "D_T");
//        databaseUrl.put(1719910148746375169L, "YT05_" + "050" + "2" + "D_T");
//        databaseUrl.put(1719910148746375170L, "YT05_" + "050" + "3" + "D_T");
//        databaseUrl.put(1719910148746375171L, "YT05_" + "050" + "4" + "D_T");
//        databaseUrl.put(1719910407815847936L, "YT06_" + "060" + "1" + "D_T");
//        databaseUrl.put(1719910407815847937L, "YT06_" + "060" + "2" + "D_T");
//        databaseUrl.put(1719910407815847938L, "YT06_" + "060" + "3" + "D_T");
//        databaseUrl.put(1719910407820042240L, "YT06_" + "060" + "4" + "D_T");

        Set<Long> satelliteIds = databaseUrl.keySet();

        FileUtil.clean(outPath);
        this.pgSatelliteService.lambdaQuery().in(BSatellite::getId, satelliteIds)
                .list().forEach(bSatellite -> {
                    log.info("开始导出 {} ", bSatellite.getCnName());
                    Long satelliteId = bSatellite.getId();

                    List<IntgPackage> packageList = pgBPackageService.lambdaQuery().eq(BPackage::getSatelliteId, satelliteId).list().stream().map(item -> IntgPackage.transEntity(item)).collect(Collectors.toList());
                    List<IntgParam> paramList = pgBParamService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId).list().stream().map(item -> IntgParam.transEntity(item)).collect(Collectors.toList());
                    List<IntgCurve> curveList = pgBCurveService.lambdaQuery().eq(BCurve::getSatelliteId, satelliteId).list().stream().map(item -> IntgCurve.transEntity(item)).collect(Collectors.toList());
                    List<IntgCurvePoint> curvePointList = pgBCurvePointService.lambdaQuery().eq(BCurvePoint::getSatelliteId, satelliteId).list().stream().map(item -> IntgCurvePoint.transEntity(item)).collect(Collectors.toList());
                    ;

                    File excelFile = new File(outPath + String.format("%s_参数导出_%s.xlsx", bSatellite.getCnName(), RandomUtil.randomNumbers(4)));

                    ExcelWriter writer = ExcelUtil.getWriter(false);

                    writer.renameSheet(0, PACKAGE_LIST);

                    writer.setSheet(PACKAGE_LIST);
                    setHeaderAlias(writer, IntgPackage.class);
                    writer.write(packageList);

                    writer.setSheet(PARAM_LIST);
                    setHeaderAlias(writer, IntgParam.class);
                    writer.write(paramList);

                    writer.setSheet(CURVE_LIST);
                    setHeaderAlias(writer, IntgCurve.class);
                    writer.write(curveList);

                    writer.setSheet(CURVE_POINT_LIST);
                    setHeaderAlias(writer, IntgCurvePoint.class);
                    writer.write(curvePointList);

                    try {
                        writer.flush(new FileOutputStream(excelFile));
                    } catch (FileNotFoundException e) {
                        throw new RuntimeException(e);
                    } finally {
                        writer.close();
                    }
                });

    }

    /**
     * 运管系统导出excel
     */
    @Test
    public void exportParamAnalysis485() {
        /* 双方卫星中文名称必须一致  */
        String outPath = "E:\\test_data\\paramExcel\\";
        Map<Long, String> databaseUrl = new HashMap<>();
        databaseUrl.put(1719910407820042261L, "YT04_" + "040" + "1" + "D_T");
//        databaseUrl.put(1719909060907421697L, "YT04_" + "040" + "2" + "D_T");
//        databaseUrl.put(1719909060907421698L, "YT04_" + "040" + "3" + "D_T");
//        databaseUrl.put(1719909060907421699L, "YT04_" + "040" + "4" + "D_T");
//        databaseUrl.put(1719910148746375168L, "YT05_" + "050" + "1" + "D_T");
//        databaseUrl.put(1719910148746375169L, "YT05_" + "050" + "2" + "D_T");
//        databaseUrl.put(1719910148746375170L, "YT05_" + "050" + "3" + "D_T");
//        databaseUrl.put(1719910148746375171L, "YT05_" + "050" + "4" + "D_T");
//        databaseUrl.put(1719910407815847936L, "YT06_" + "060" + "1" + "D_T");
//        databaseUrl.put(1719910407815847937L, "YT06_" + "060" + "2" + "D_T");
//        databaseUrl.put(1719910407815847938L, "YT06_" + "060" + "3" + "D_T");
//        databaseUrl.put(1719910407820042240L, "YT06_" + "060" + "4" + "D_T");
        Set<Long> satelliteIds = databaseUrl.keySet();
        FileUtil.clean(outPath);
        this.pgSatelliteService.lambdaQuery().in(BSatellite::getId, satelliteIds)
                .list().forEach(bSatellite -> {
                    log.info("开始导出 {} ", bSatellite.getCnName());
                    Long satelliteId = bSatellite.getId();

                    List<IntgPackage> packageList = pgBPackageService.lambdaQuery().eq(BPackage::getSatelliteId, satelliteId).list().stream().map(item -> IntgPackage.transEntity(item)).collect(Collectors.toList());
                    List<IntgParam> paramList = pgBParamService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId).list().stream().map(item -> IntgParam.transEntity(item)).collect(Collectors.toList());
                    List<IntgCurve> curveList = pgBCurveService.lambdaQuery().eq(BCurve::getSatelliteId, satelliteId).list().stream().map(item -> IntgCurve.transEntity(item)).collect(Collectors.toList());
                    List<IntgCurvePoint> curvePointList = pgBCurvePointService.lambdaQuery().eq(BCurvePoint::getSatelliteId, satelliteId).list().stream().map(item -> IntgCurvePoint.transEntity(item)).collect(Collectors.toList());
                    List<IntgTemperature> temperatureList = pgbTemperatureService.lambdaQuery().eq(BTemperature::getSatelliteId, satelliteId).list().stream().map(item -> IntgTemperature.transEntity(item)).collect(Collectors.toList());

                    File excelFile = new File(outPath + String.format("%s_参数导出_%s.xlsx", bSatellite.getCnName(), RandomUtil.randomNumbers(4)));

                    ExcelWriter writer = ExcelUtil.getWriter(false);
                    writer.renameSheet(0, PACKAGE_LIST);

                    writer.setSheet(PACKAGE_LIST);
                    setHeaderAlias(writer, IntgPackage.class);
                    writer.write(packageList);

                    writer.setSheet(PARAM_LIST);
                    setHeaderAlias(writer, IntgParam.class);
                    writer.write(paramList);

                    writer.setSheet(CURVE_LIST);
                    setHeaderAlias(writer, IntgCurve.class);
                    writer.write(curveList);

                    writer.setSheet(CURVE_POINT_LIST);
                    setHeaderAlias(writer, IntgCurvePoint.class);
                    writer.write(curvePointList);

                    writer.setSheet(TEMPERATURE_LIST);
                    setHeaderAlias(writer, IntgTemperature.class);
                    writer.write(temperatureList);

                    try {
                        writer.flush(new FileOutputStream(excelFile));
                    } catch (FileNotFoundException e) {
                        throw new RuntimeException(e);
                    } finally {
                        writer.close();
                    }
                });

    }

    public static void setHeaderAlias(ExcelWriter writer, Class cls) {
        List<Field> fields = Arrays.stream(cls.getDeclaredFields()).collect(Collectors.toList());
        List<String> rows = new ArrayList<>();
        AtomicInteger count = new AtomicInteger(0);
        for (Field filed : fields) {
            rows.add(filed.getName());
            writer.getSheet().setColumnWidth(count.getAndIncrement(), 255 * 5 * filed.getName().length());
        }
        writer.writeHeadRow(rows);
    }

}
