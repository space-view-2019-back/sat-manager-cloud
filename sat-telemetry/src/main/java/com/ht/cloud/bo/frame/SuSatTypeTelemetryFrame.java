package com.ht.cloud.bo.frame;

/**
 * @program: sat-manager-cloud
 * @description: 苏丹一号类型的遥测帧
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ht.cloud.bo.pkg.SuSatTypeTelemetryPackage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.CheckSumDataTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * 和苏丹一号同一类型的遥测帧 使用此类处理，格式如下：
 * 帧同步码|卫星识别码|固定遥测区|帧计数|主导头|帧数据域|差错控制域
 */
@Getter
@Setter
@NoArgsConstructor
@Slf4j
public class SuSatTypeTelemetryFrame extends BaseTelemetryFrame {
    private String frame;                                           // 遥测帧数据(Hex)
    private String frameBin;                                        // 遥测帧数据(Hex)

    /* 遥测帧内容 */
    private String frameHead;                                       // 帧同步码,帧头(Bin)
    private String identificationCode;                              // 卫星识别码(Bin)
    private String fixedPackageData;                                // 固定遥测区(Bin)
    private String frameCount;                                      // 帧计数(Bin)
    private String packageHeaderIndex;                              // 主导头指针(从0开始)，Bin
    private String encryptedData;                                   // 帧数据域(加扰)，Bin
    private String decryptedData;                                   // 帧数据域(未加扰)，Bin
    private String allPackageData;                                  // 将要被处理的数据("截取掉无用数据的数据"或与"上一遥测帧剩余数据拼接后的数据"，未加扰)，二进制

    private String checkSum;                                        // 差错控制域，Bin
    private String calcCheckSumData;                                // 用来计算差错控制域的数据，Bin
    private String calcCheckSum;                                    // 根据帧数据域计算出的差错控制码，Bin

    private String remainingData;                                   // 当前遥测帧留给下一遥测帧的部分数据，二进制
    private Boolean isValid;                                        // 遥测帧是否校验通过

    private SuSatTypeTelemetryFrame preFrame;                       // 前一连续遥测帧

    private String fixedPackageCode;                                // 固定遥包包代号，Bin
    @JsonIgnore
    private SuSatTypeTelemetryPackage fixedPackage;                 // 固定遥测包（实时）
    @JsonIgnore
    private List<SuSatTypeTelemetryPackage> delayedFixedPackages = new ArrayList<>();     // 固定遥测包（延时）
    @JsonIgnore
    private List<SuSatTypeTelemetryPackage> packages;               // 帧数据域中包含的遥测数据包

    private long satelliteId;                                       // 遥测帧所属卫星id
    private BSatellite satellite;                                   // 卫星id对应实体
    private BTelemetryFormat telemetryFormat;                       // 解析规则
    private ObjectNode frameConfig;                                 // 遥测帧配置
    private ObjectNode packageConfig;                               // 遥测包配置
    private int packageHeaderLength;                                // 遥测包主导头Bin长度

    private Long telemetryPlanId;                                   // 遥测帧对应的遥测圈次id

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime frameInsertTime;                          // 遥测帧插入时间
    private Boolean needCorrectTime = true;                         // 是否需要进行星时校准
    private Boolean needHealthCheck = true;                         // 是否需要健康判读
    private Boolean needPushByWebSocket = true;                     // 是否需要WebSocket推送

    public SuSatTypeTelemetryFrame(Long satelliteId, String frame, LocalDateTime frameInsertTime,
                                   Boolean needCorrectTime, Boolean needHealthCheck, Boolean needPushByWebSocket,
                                   Long telemetryPlanId) {
        this.satelliteId = satelliteId;
        this.telemetryPlanId = telemetryPlanId;
        this.frameInsertTime = frameInsertTime == null ? LocalDateTime.now() : frameInsertTime;
        if (ObjectUtil.isNotNull(needCorrectTime)) {
            this.needCorrectTime = needCorrectTime;
        }
        if (ObjectUtil.isNotNull(needHealthCheck)) {
            this.needHealthCheck = needHealthCheck;
        }
        if (ObjectUtil.isNotNull(needPushByWebSocket)) {
            this.needPushByWebSocket = needPushByWebSocket;
        }
        /* 获取当前星详情与解析规则 */
        this.satellite = JacksonUtil.parseObject(
                ServiceUtil.serviceUtil.redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSATELLITE, String.valueOf(satelliteId)).toString(),
                BSatellite.class);
        this.telemetryFormat = JacksonUtil.parseObject(
                ServiceUtil.serviceUtil.redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BTELEMETRYFORMAT, String.valueOf(satelliteId)).toString(),
                BTelemetryFormat.class
        );
        /* 输出解析日志 */
        String logInfo = String.format("%s开始解析遥测帧%s", this.satellite.getCnName(), frame);
        log.info(logInfo);
        SatLogUtil.sendTelemetryUnpackLog(logInfo, satelliteId);
        /* 获取配置 */
        String frameConfig = this.telemetryFormat.getFrameConfig();
        String packageConfig = this.telemetryFormat.getPackageConfig();
        this.frameConfig = JacksonUtil.parseObject(frameConfig, ObjectNode.class);
        this.packageConfig = JacksonUtil.parseObject(packageConfig, ObjectNode.class);
        /* 获取包主导头长度 */
        JsonNode packageHeaderLength = this.packageConfig.get("包主导头二进制长度");
        if (packageHeaderLength.isNull()) {
            throw new RuntimeException("packageConfig中未配置包主导头二进制长度！");
        }
        this.packageHeaderLength = packageHeaderLength.asInt();
        /* 设置帧数据 */
        this.frame = frame;
        this.frameBin = HexUtil.hex2Bin(frame);
    }

    @Override
    public void unpack() throws Exception {
        TimeInterval timer = DateUtil.timer();
        /* 校验遥测帧是否重复 */
        Object unpackedFlag = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, this.satelliteId), this.frame);
        int frameExpireTime = Integer.parseInt(ServiceUtil.serviceUtil.redisService.get(RedisGlobalConstant.STRING_SMC_TELEMETRY_FRAME_EXPIRE_TIME).toString());
        if (ObjectUtil.isNull(unpackedFlag)) {
            /* 记录已解析帧 */
            ServiceUtil.serviceUtil.redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, this.satelliteId), this.frame, 1, frameExpireTime);
        } else {
            /* 重新计时 */
            ServiceUtil.serviceUtil.redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, this.satelliteId), this.frame, 1, frameExpireTime);
            log.info("{}遥测帧{}重复，已抛弃！", this.satellite.getCnName(), frame);
            return;
        }
        /* 提取数据 */
        this.extract();
        /* 数据解密及校验 */
        this.decryptAndVerify();
        /* 构建BFrameData对象 */
        BFrameData frameData = new BFrameData();
        frameData.setFrameData(this.frame);
        frameData.setDelayFlag(0);
        frameData.setInsertTime(this.frameInsertTime);
        frameData.setSatelliteId(this.satelliteId);
        frameData.setIsValid(this.isValid);
        frameData.setTelemetryPlanId(this.telemetryPlanId);
        /* 校验遥测帧正确性 */
        if (!this.isValid) { // 校验不通过 入库返回
            this.saveTelemetryFrame(frameData);
            return;
        }
        /* 判断遥测帧连续性，并进行相应操作 */
        this.doIfContinuous();
        /* 判断当前帧帧数据域有无数据包 */
        boolean isPackageDataEmpty = this.isPackageDataEmpty();
        /* 遥测帧拆包 */
        if (!isPackageDataEmpty) {
            this.getTelemetryPackage();
        }
        /* 输出拆出的遥测包 */
        this.printTelemetryPackages();
        /* 遥测包解析 */
        List<BParamData> paramDataList = new ArrayList<>();
        paramDataList.addAll(this.unpackFixedPackages());
        paramDataList.addAll(this.unpackNormalPackages());
        /* 存储遥测帧 */
        Object satelliteTimeObj = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, this.satelliteId), "satelliteTime");
        frameData.setSatelliteTime(DateUtil.toLocalDateTime(satelliteTimeObj.toString(), "yyyy-MM-dd HH:mm:ss"));
        this.saveTelemetryFrame(frameData);
        /* 发送解析后数据到MQ中 */
        this.sendParamDataToMQ(paramDataList);
        /* 缓存当前帧到Redis */
        this.cacheTelemetryFrame();
        log.info("遥测帧解析耗时:{}ms", timer.interval());
    }

    @Override
    public void extract() {
        Matcher matcher = RegexUtil.getMatcher(this.telemetryFormat.getFrameRegex(), this.frameBin);
        if (!matcher.find()) {
            throw new RuntimeException("传入数据中不存在遥测帧信息");
        }
        this.frameHead = matcher.group(1);
        this.identificationCode = matcher.group(2);
        this.fixedPackageData = matcher.group(3);
        this.frameCount = matcher.group(4);
        this.packageHeaderIndex = matcher.group(5);
        this.encryptedData = matcher.group(6);
        this.checkSum = matcher.group(7);
    }

    @Override
    public void decryptAndVerify() {
        this.isValid = true;
        /* 正式环境一般传入加扰数据，这里对未加扰数据也做兼容处理 */
        // 数据解扰
        this.decrypt();
        /* 判断数据是否正确 */
        if (!this.verify()) {// 数据不正常，说明数据可能是未加扰数据
            String temp = this.decryptedData;
            this.decryptedData = this.encryptedData;
            this.encryptedData = temp;
            // 再次计算
            if (!this.verify()) {
                this.isValid = false;
                String logInfo = String.format("%s帧%s,差错控制域错误(%s)", this.satellite.getCnName(), this.frame, HexUtil.bin2Hex(this.calcCheckSum));
                log.info(logInfo);
                SatLogUtil.sendTelemetryUnpackLog(logInfo, satelliteId);
            }
        }
    }

    @Override
    public void decrypt() {
        /* SuSatTypeTelemetry解密方法为双字节异或 */
        JsonNode xorKey = frameConfig.get("异或码(hex)");
        if (xorKey.isNull()) {
            throw new RuntimeException("未设置异或码(hex)！");
        }
        this.decryptedData = CalculateUtil.doubleByteXorForBin(this.encryptedData, xorKey.asText());
    }

    @Override
    public boolean verify() {
        this.getCalcCheckSumData();
        this.calcCheckSum();
        return this.checkSum.equals(this.calcCheckSum);
    }

    @Override
    public void getCalcCheckSumData() {
        JsonNode checkSumDataTypeNode = frameConfig.get("校验码数据类型");
        if (checkSumDataTypeNode.isNull()) {
            throw new RuntimeException("未设置差错控制域校验码数据类型！");
        }
        String checkSumDataType = checkSumDataTypeNode.asText();
        CheckSumDataTypeEnum checkSumDataTypeEnum = CheckSumDataTypeEnum.getEnumByType(checkSumDataType);

        String data;
        switch (checkSumDataTypeEnum) {
            case DECRYPTED_DATA:
                data = this.decryptedData;
                break;
            case ENCRYPTED_DATA:
                data = this.encryptedData;
                break;
            default:
                throw new RuntimeException("差错控制域所用数据类型错误！");
        }
        this.calcCheckSumData = StrUtil.concat(true, this.frameHead, this.identificationCode
                , this.fixedPackageData, this.frameCount, this.packageHeaderIndex, data);
    }

    @Override
    public void calcCheckSum() {
        this.calcCheckSum = CalculateUtil.getCheckSumForBin(this.calcCheckSumData);
    }

    @Override
    public boolean isContinuous() {
        /* 获取上一帧数据 */
        Object preFrameJson = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), "telemetryFrame");
        if (preFrameJson == null || StrUtil.isEmpty(preFrameJson.toString())) {
            return false;
        }
        this.preFrame = JacksonUtil.parseObject(preFrameJson.toString(), SuSatTypeTelemetryFrame.class);
        int preFrameCount = Integer.parseInt(this.preFrame.getFrameCount(), 2);
        /* 计算当前帧计数 */
        int currentFrameCount = Integer.parseInt(this.frameCount, 2);
        /* 计算帧计数循环最大值 */
        int circleNum = 2 << (this.frameCount.length() - 1);
        /* 判断遥测帧是否连续 */
        if (CalculateUtil.circleAdd(preFrameCount, 1, circleNum) == currentFrameCount) {
            return true;
        }
        this.preFrame = null;
        return false;
    }

    @Override
    public void doIfContinuous() {
        /* 如果遥测帧连续 */
        if (this.isContinuous()) {
            String preFrameRemainingData = this.preFrame.getRemainingData();
            if (StrUtil.isNotEmpty(preFrameRemainingData)
                    && StrUtil.isNotEmpty(preFrameRemainingData.replaceAll("10101010", ""))) {
                // 与上一遥测帧剩余数据拼接
                this.allPackageData = (preFrameRemainingData == null ? "" : preFrameRemainingData) + this.decryptedData;
                return;
            }
        }
        /* 如果不连续或上一帧遗留数据不是遥测包主导头，则截取掉主导头指针前数据 */
        int packageHeaderIndexDec = Integer.parseInt(this.packageHeaderIndex, 2);// 当前帧起始包index
        this.allPackageData = this.decryptedData.substring(packageHeaderIndexDec << 3);
    }

    @Override
    public boolean isPackageDataEmpty() {
        JsonNode emptyFramePackageHeaderIndex = this.frameConfig.get("空帧主导头(bin)");
        if (emptyFramePackageHeaderIndex.isNull()) {
            throw new RuntimeException("未设置空帧主导头(bin)！");
        }
        return emptyFramePackageHeaderIndex.asText().equals(this.packageHeaderIndex);
    }

    @Override
    public void getTelemetryPackage() {
        this.packages = new ArrayList<>();

        /* 先将固定遥测区数据转为固定遥测包 */
        this.fixedPackage = this.getFixedTelemetryPackage();

        /* 解析遥测帧数据域的内容为遥测包 */
        for (; ; ) {
            /* 判断剩余空间是否足够存放包主导头 */
            if (!this.hasNextPackageHeader(this.allPackageData)) {
                this.remainingData = this.allPackageData;
                break;
            }
            /* 获取遥测包内容并校验 */
            Matcher pkgMatcher = RegexUtil.getMatcher(this.telemetryFormat.getPackageRegex(), this.allPackageData);
            if (!pkgMatcher.find()) {
                /* 遥测包格式不正确 直接返回 */
                break;
            }
            /* 设置遥测包数据 */
            SuSatTypeTelemetryPackage pkg = new SuSatTypeTelemetryPackage();
            pkg.setFrame(this);
            // 包识别部分
            pkg.setVersion(pkgMatcher.group(1));
            pkg.setType(pkgMatcher.group(2));
            pkg.setSubHeaderSign(pkgMatcher.group(3));
            String packageContentType = pkgMatcher.group(4);
            pkg.setPackageContentType(packageContentType);
            String delayFlag = StrUtil.sub(packageContentType, 0, 1);
            pkg.setDelayFlag(delayFlag);
            pkg.setDelayed("1".equals(delayFlag));
            String packageType = packageContentType.substring(packageContentType.length() - 8);
            pkg.setPackageType(packageType);
            // 包顺序控制
            pkg.setGroupSign(pkgMatcher.group(5));
            pkg.setPackageCount(pkgMatcher.group(6));
            String packageLen = pkgMatcher.group(7);
            pkg.setPackageLen(packageLen);
            int packageDataBinLen = (Integer.parseInt(packageLen, 2) + 1) << 3;
            String packageData = StrUtil.subWithLength(this.allPackageData, this.packageHeaderLength, packageDataBinLen);
            pkg.setPackageData(packageData);
            /* 判断当前遥测包类型 */
            String packageTypeHex = HexUtil.bin2Hex(packageType);
            Object pkgObj = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG, this.satelliteId), packageTypeHex);
            if (pkgObj == null) {// 若包类型不存在则直接截取掉这部分包数据 然后continue
                log.error("{}包类型({})不存在", this.satellite.getCnName(), packageTypeHex);
                if (this.allPackageData.length() <= this.packageHeaderLength + packageDataBinLen) {
                    this.remainingData = this.allPackageData;
                    break;
                }
                this.allPackageData = this.allPackageData.substring(this.packageHeaderLength + packageDataBinLen);
                continue;
            }
            pkg.setSatelliteCnName(this.satellite.getCnName());
            pkg.setBPackage(JacksonUtil.parseObject(pkgObj.toString(), BPackage.class)); // 设置对应的bPkg

            /* 判断剩余空间是否够存放一个完整的遥测包 */
            if (this.allPackageData.length() < this.packageHeaderLength + packageDataBinLen) {
                this.remainingData = this.allPackageData;
                break;
            } else {
                if (this.fixedPackageCode.equals(packageType)) {
                    this.delayedFixedPackages.add(pkg);
                } else {
                    this.packages.add(pkg);
                }

                /* 去除已拆包数据 */
                this.allPackageData = this.allPackageData.substring(this.packageHeaderLength + packageDataBinLen);
            }
        }
    }

    @Override
    public void saveTelemetryFrame(BFrameData frameData) {
        CachedThreadPoolSingleton.getInstance().execute(() -> ServiceUtil.serviceUtil.frameDataService.save(frameData));
    }

    @Override
    public void cacheTelemetryFrame() {
        SuSatTypeTelemetryFrame preFrame = this.getPreFrame();
        if (preFrame != null) {
            preFrame.setPreFrame(null);
        }
        ServiceUtil.serviceUtil.redisService.hSet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, this.satelliteId)
                , "telemetryFrame", JacksonUtil.toJsonString(this));
    }

    @Override
    public void printTelemetryPackages() {
        List<SuSatTypeTelemetryPackage> outputPackages = new ArrayList<>();
        outputPackages.add(this.fixedPackage);
        outputPackages.addAll(this.delayedFixedPackages);
        outputPackages.addAll(this.packages);
        List<String> pkgDescList = outputPackages.stream()
                .map(e -> (e.isDelayed() ? "延时" : "实时") + e.getBPackage().getPkgDesc())
                .collect(Collectors.toList());

        String logInfo = String.format("%s帧%s拆包成功，共拆出%s个包：%s", this.satellite.getCnName(), this.frame, pkgDescList.size(), pkgDescList);
        log.info(logInfo);
        SatLogUtil.sendTelemetryUnpackLog(logInfo, satelliteId);
    }

    /**
     * 获取实时固定遥测包
     */
    private SuSatTypeTelemetryPackage getFixedTelemetryPackage() {
        /* 获取对应星固定遥测包的包代号 */
        JsonNode fixedPackageCode = this.packageConfig.get("固定遥测包代号(bin)");
        if (fixedPackageCode.isNull()) {
            throw new RuntimeException("packageConfig中未配置固定遥测包代号(bin)！");
        }
        this.fixedPackageCode = fixedPackageCode.asText();
        Object pkgObj = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG, this.satelliteId), HexUtil.bin2Hex(this.fixedPackageCode));
        SuSatTypeTelemetryPackage pkg = new SuSatTypeTelemetryPackage();
        pkg.setFrame(this);
        pkg.setPackageType(this.fixedPackageCode);
        pkg.setDelayed(false);
        pkg.setDelayFlag("0");
        pkg.setPackageData(this.fixedPackageData);
        pkg.setSatelliteCnName(this.satellite.getCnName());
        pkg.setBPackage(JacksonUtil.parseObject(pkgObj.toString(), BPackage.class)); // 设置对应的bPkg
        return pkg;
    }

    /**
     * 遥测帧数据域中是否还有遥测包
     */
    private boolean hasNextPackageHeader(String restData) {
        return restData.length() > this.packageHeaderLength;
    }

    /**
     * 解析固定遥测/延时固定遥测包
     */
    private List<BParamData> unpackFixedPackages() {
        List<SuSatTypeTelemetryPackage> fixedPackages = new ArrayList<>();
        fixedPackages.add(this.fixedPackage);
        fixedPackages.addAll(this.delayedFixedPackages);

        List<BParamData> paramDataList = new ArrayList<>();
        fixedPackages.forEach(pkg -> paramDataList.addAll(pkg.unpack(this.frameInsertTime)));
        return paramDataList;
    }

    /**
     * 解析非固定遥测包
     */
    private List<BParamData> unpackNormalPackages() throws Exception {
        CountDownLatch countDownLatch = new CountDownLatch(this.packages.size());
        List<SuSatTypeTelemetryPackage> pkgList;
        Object packages = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), "telemetryPackages");
        ServiceUtil.serviceUtil.redisService.hDel(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), "telemetryPackages");
        if (packages == null) {
            pkgList = this.packages;
        } else {
            pkgList = JacksonUtil.parseObject(packages.toString(), new TypeReference<List<SuSatTypeTelemetryPackage>>() {
            });
            pkgList.addAll(this.packages);
        }

        List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
        pkgList.forEach(pkg -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                List<BParamData> unpackedData = pkg.unpack(this.frameInsertTime);
                paramDataList.addAll(unpackedData);
                countDownLatch.countDown();
            });
        });
        countDownLatch.await();
        return paramDataList;
    }

    /**
     * 将遥测参数发送到MQ用于健康判读与入库
     *
     * @param paramDataList 待发送的遥测参数List
     */
    private void sendParamDataToMQ(List<BParamData> paramDataList) {
        /* 按包发送遥测参数消息给健康判读所用MQ */
        String message = JacksonUtil.toJsonString(paramDataList);
        String hashKey = String.valueOf(IdUtil.getSnowflake(1, 1).nextId());
        ServiceUtil.serviceUtil.rocketMQTemplate.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG, message, hashKey, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                //发送失败
                if (!SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
                    log.error("遥测帧{}中遥测参数发送给健康判读微服务失败！", frame);
                }
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("遥测帧{}中遥测参数发送给健康判读微服务失败！", frame);
            }
        });
    }
}
