package com.ht.cloud.telemetry.frame;

/**
 * @program: sat-manager-cloud
 * @description: 苏丹一号类型的遥测帧
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.entity.BPackageData;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.entity.BParamData;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.enums.DelayFlagEnum;
import com.ht.cloud.model.vo.FrameUnpackResult;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.telemetry.param.ProtocolParam;
import com.ht.cloud.telemetry.pkg.RegularTelemetryPackage;
import com.ht.cloud.utils.*;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * 和苏丹一号同一类型的遥测帧 使用此类处理，格式如下：
 * 帧同步码|卫星识别码|固定遥测区|帧计数|主导头|帧数据域|差错控制域
 */
@Slf4j
@Getter
@Setter
public class RegularTelemetryFrame extends BaseTelemetryFrame {
    /* 遥测帧内容 */
    private byte[] fixedPackageData;                                // 固定遥测区
    private byte[] count;                                           // 帧计数
    private byte[] firstPackageHeaderPointer;                       // 主导头指针(从0开始)
    private byte[] encryptedData;                                   // 帧数据域(加扰)
    private byte[] decryptedData;                                   // 帧数据域(未加扰)
    private byte[] allPackageData;                                  // 将要被处理的数据("截取掉无用数据的数据"或与"上一遥测帧剩余数据拼接后的数据"，未加扰)
    private byte[] checksum;                                        // 差错控制域

    private RegularTelemetryFrame preFrame;                         // 前一连续遥测帧

    private Integer firstPackageHeaderPointerIndex;
    private BSatellite.RegularFrameParseConfig frameParseConfig;    // 解析配置
    private RegularTelemetryPackage.PackageSearchResult packageSearchResult; // 遥测帧包匹配结果

    public RegularTelemetryFrame(BSatellite satellite, TelemetryParseConfig parseConfig, byte[] frame) {
        super(satellite, parseConfig, frame);
        this.frameParseConfig = satellite.getRegularFrameParseConfig();
    }

    @Override
    public FrameUnpackResult unpack() throws Exception {
        TimerUtil.begin("遥测解析计时");

        /* 提取数据 */
        // TimerUtil.begin("遥测帧提取");
        this.extract();
        // TimerUtil.finish("遥测帧提取");

        /* 数据解密及校验 */
        // TimerUtil.begin("遥测帧解扰&CRC计算");
        this.valid = this.decryptAndVerify();
        if (!this.valid) {
            // 校验不通过，抛弃
            return null;
        }
        // TimerUtil.finish("遥测帧解扰&CRC计算");

        /* 判断遥测帧连续性，并进行相应操作 */
        this.concatFrame();

        /* 进行遥测帧拆包 */
        // TimerUtil.begin("遥测帧拆包");
        this.packageSearchResult = this.unzipFrame();
        // TimerUtil.finish("遥测帧拆包");

        /* 遥测包解析 */
        TimerUtil.begin("遥测包解析");
        super.setSatelliteTime(this.packageSearchResult.getRealtimeSatelliteTime());
        List<BPackageData> packageDataList = this.unpackPackages();
        TimerUtil.finish("遥测包解析");

        /* 生产BFrameData */
        FrameUnpackResult frameUnpackResult = new FrameUnpackResult(super.makeBFrameData(), packageDataList);

        /* 缓存当前帧到本地内存，作为下一帧遥测帧的上一帧遥测帧信息 */
        CacheManager.cacheRegularTelemetryFrame(this);

        /* 日志输出 */
        TimerUtil.finish("遥测解析计时");
        return frameUnpackResult;
    }

    /**
     * 遥测帧字段提取
     */
    public void extract() {
        BSatellite.RegularFrameParseConfig config = this.frameParseConfig;
        byte[] frameMatchIdentifier = config.getFrameMatchIdentifier();
        int index = ByteUtil.indexOf(this.data, frameMatchIdentifier);
        if (index == -1) {
            throw new RuntimeException("传入数据中不存在遥测帧信息");
        }
        this.data = ByteUtil.subByLength(this.data, index, config.getFrameByteLen());
        this.fixedPackageData = ByteUtil.subByLength(this.data, config.getFixedPackageDataByteStart(), config.getFixedPackageDataByteLen());
        this.count = ByteUtil.subByLength(this.data, config.getFrameCountByteStart(), config.getFrameCountByteLen());
        this.data = ByteUtil.subByLength(this.data, index, config.getFrameByteLen());
        this.firstPackageHeaderPointer = ByteUtil.subByLength(this.data, config.getFirstPackageHeaderPointerByteStart(), config.getFirstPackageHeaderPointerByteLen());
        aesDecryptedData(config, fixedPackageData, data);
    }

    /* 数据AES解密 */
    public void aesDecryptedData(BSatellite.RegularFrameParseConfig config, byte[] fixedPackageData, byte[] frameData) {
        BSatellite.AesParseConfig aesParseConfig = frameParseConfig.getAesParseConfig();
        if (ObjectUtil.isNull(aesParseConfig)) {
            this.encryptedData = ByteUtil.subByLength(frameData, config.getDataByteStart(), config.getDataByteLen());
            this.checksum = ByteUtil.subByLength(frameData, config.getChecksumByteStart(), config.getChecksumByteLen());
            return;
        }
        byte[] aesPackageData = ByteUtil.subByLength(frameData, config.getDataByteStart(), config.getDataByteLen());
        //判断主参数
        BParamData controlParamB = getAesFixedData(aesParseConfig.getLockParamCfgB(), fixedPackageData);
        BParamData controlParamA = getAesFixedData(aesParseConfig.getLockParamCfgA(), fixedPackageData);
        log.info("{}@{} #### {}@{}", controlParamB.getParaCode(), controlParamB.getParamValueDetail(), controlParamA.getParaCode(), controlParamA.getParamValueDetail());
        BParamData telemetryEncrypt, instructionEncrypt, encryptSeq;
        BSatellite.AesParamParseConfig telemetryEncryptCfg, instructionEncryptCfg;
        //测控B锁定，使用B机
        if (aesParseConfig.getLockParamCfgB().getValue().equals(controlParamB.getRawValue())) {
            telemetryEncrypt = getAesFixedData(aesParseConfig.getTelemetryEncryptCfgB(), fixedPackageData);
            instructionEncrypt = getAesFixedData(aesParseConfig.getInstructionEncryptCfgB(), fixedPackageData);
            encryptSeq = getAesFixedData(aesParseConfig.getEncryptSeqParamB(), fixedPackageData);
            telemetryEncryptCfg = aesParseConfig.getTelemetryEncryptCfgB();
            instructionEncryptCfg = aesParseConfig.getInstructionEncryptCfgB();
        } else {
            telemetryEncrypt = getAesFixedData(aesParseConfig.getTelemetryEncryptCfgA(), fixedPackageData);
            instructionEncrypt = getAesFixedData(aesParseConfig.getInstructionEncryptCfgA(), fixedPackageData);
            encryptSeq = getAesFixedData(aesParseConfig.getEncryptSeqParamA(), fixedPackageData);
            telemetryEncryptCfg = aesParseConfig.getTelemetryEncryptCfgA();
            instructionEncryptCfg = aesParseConfig.getInstructionEncryptCfgA();
        }
        int keySeq = encryptSeq.getParamValue().intValue();
        setAesKey(telemetryEncryptCfg, telemetryEncrypt, Boolean.TRUE, keySeq);
        setAesKey(instructionEncryptCfg, instructionEncrypt, Boolean.FALSE, keySeq);
        String useKey = CacheManager.getSatelliteUseAesKeyMap().get(satelliteId);
        if (StrUtil.isBlank(useKey)) {
            setAesData(config, aesPackageData);
            return;
        }
        try {
            //数据解密
            setAesData(config, HexUtil.hexToBytes(AESUtil.aesCbcNoPaddingDecrypt(useKey, ByteUtil.toHex(aesPackageData))));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void setAesData(BSatellite.RegularFrameParseConfig config, byte[] aesPackageData) {
        this.encryptedData = ByteUtil.subByLength(aesPackageData, 0, config.getDataByteLen() - config.getChecksumByteLen());
        this.checksum = ByteUtil.subByLength(aesPackageData, config.getChecksumByteStart(), config.getChecksumByteLen());
    }


    public void setAesKey(BSatellite.AesParamParseConfig aesParamParseConfig, BParamData paramData, boolean isTelemetry, int keySeq) {
        //进入密码模式
        if (aesParamParseConfig.getValue().equals(paramData.getRawValue())) {
            String aesKey = CacheManager.getCacheAesKey(this.satelliteId, isTelemetry, keySeq);
            log.info("isTelemetry[{}],{}状态{},使用秘钥{}@{}", isTelemetry, paramData.getParaCode(), paramData.getParamValueDetail(), keySeq, aesKey);
            //设置秘钥
            if (isTelemetry) {
                CacheManager.getSatelliteUseAesKeyMap().put(this.satelliteId, aesKey);
            } else {
                SpringUtil.getBean(IRedisService.class).hSet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_AES_KEY, this.satelliteId.toString(), aesKey);
            }
        } else {
            //清除密码模式
            if (isTelemetry) {
                CacheManager.getSatelliteUseAesKeyMap().remove(this.satelliteId);
            } else {
                SpringUtil.getBean(IRedisService.class).hDel(RedisGlobalConstant.HASH_SMC_INSTRUCTION_AES_KEY, this.satelliteId.toString());
            }
        }
    }


    public BParamData getAesFixedData(BSatellite.AesParamParseConfig aesParamParseConfig, byte[] data) {
        return getAesFixedData(aesParamParseConfig.getPramCode(), data);
    }

    public BParamData getAesFixedData(String paramCode, byte[] data) {
        BParam param = CacheManager.getBParam(satelliteId, paramCode);
        ProtocolParam protocolParam = CacheManager.getParamIdProtocolParamCache(param.getId());
        try {
            return protocolParam.unpack(null, delayFlag, data, null, null, Boolean.FALSE);
        } catch (Exception e) {
            log.error("卫星[{}]参数[{}]提取异常！", param.getSatelliteId(), param.getParaCode());
            e.printStackTrace();
            return null;
        }
    }

    /**
     * 数据解扰及验证差错控制域
     */
    public Boolean decryptAndVerify() {
        /* 正式环境一般传入加扰数据，这里对未加扰数据也做兼容处理 */
        // 数据解扰
        // TimerUtil.begin("遥测帧解扰");
        this.decrypt();
        // TimerUtil.finish("遥测帧解扰");

        /* 判断数据是否正确 */
        if (this.verifyChecksum()) {
            // 数据正确直接返回
            return true;
        }

        // 数据错误，说明数据可能是未加扰数据，交换数据再次计算校验和
        byte[] temp = this.decryptedData;
        this.decryptedData = this.encryptedData;
        this.encryptedData = temp;
        if (this.verifyChecksum()) {
            // 确定数据为未加扰数据
            return true;
        }

        // 确定数据为错误数据
        log.info("{}帧差错控制域错误", this.satelliteCnName);
        return false;
    }

    public void decrypt() {
        /* RegularTelemetry解密方法为双字节异或，异或字均为09D7 */
        this.decryptedData = TelemetryUtil.xorFor09D7(this.encryptedData);
    }

    /**
     * 对比差错控制域是否一致
     */
    public boolean verifyChecksum() {
        return ByteUtil.toInt(this.checksum) == TelemetryUtil.calculateChecksum(this.produceCheckSumCalcData());
    }

    /**
     * 生产累加和计算数据
     */
    private byte[] produceCheckSumCalcData() {
        byte[] pkgZoneData = switch (this.frameParseConfig.getCheckSumDataType()) {
            case "decryptedData" -> this.decryptedData;
            case "encryptedData" -> this.encryptedData;
            default -> throw new RuntimeException("差错控制域所用数据类型错误！");
        };
        return ByteUtil.concat(
                this.frameParseConfig.getFrameMatchIdentifier(),
                this.fixedPackageData,
                this.count,
                this.firstPackageHeaderPointer,
                pkgZoneData);
    }

    /**
     * 校验遥测帧连续性
     */
    public Boolean checkContinuous() {
        super.frameCount = ByteUtil.toInt(this.count);
        /* 获取上一帧数据 */
        this.preFrame = CacheManager.getRegularTelemetryFrame(this.satelliteId, this.taskId);
        if (this.preFrame == null) {
            return false;
        }
        /* 判断遥测帧是否连续 */
        if (CalculateUtil.circleAdd(this.preFrame.getFrameCount(), 1, 256) == frameCount) {
            return true;
        }
        this.preFrame = null;
        return false;
    }

    /**
     * 校验遥测帧连续性
     */
    public void concatFrame() {
        /* 计算当前帧起始包index */
        this.firstPackageHeaderPointerIndex = ByteUtil.toInt(this.firstPackageHeaderPointer);
        /* 如果遥测帧连续 */
        if (this.checkContinuous()) {
            byte[] preFrameRemainingData = this.preFrame.getLeftData();
            if (preFrameRemainingData != null) {
                // 与上一遥测帧剩余数据拼接，this.packageDataSearchIndex保持默认的0
                this.firstPackageHeaderPointerIndex += preFrameRemainingData.length;
                this.allPackageData = ByteUtil.concat(preFrameRemainingData, this.decryptedData);
                return;
            }
        }
        /* 如果不连续或上一帧遗留数据不是遥测包主导头，则截取掉主导头指针前数据 */
        this.allPackageData = this.decryptedData;
    }

    /**
     * 遥测帧数据拆分为遥测包
     */
    public RegularTelemetryPackage.PackageSearchResult unzipFrame() throws Exception {
        RegularTelemetryPackage.PackageSearchResult packageSearchResult = new RegularTelemetryPackage.PackageSearchResult();
        packageSearchResult.setSatellite(satellite);
        packageSearchResult.setSatelliteId(satelliteId);
        packageSearchResult.setParseConfig(parseConfig);

        /* 将固定遥测区数据转为固定遥测包 */
        packageSearchResult.setFixedPackage(this.getFixedTelemetryPackage());

        /* 解析搜索遥测帧数据域 */
        RegularTelemetryPackage.searchAll(
                packageSearchResult,
                this.satellite, this.parseConfig, this.preFrame, this.valid, this.allPackageData,
                this.firstPackageHeaderPointerIndex);

        /* 设置遗留数据 */
        this.leftData = packageSearchResult.getLeftData();

        /* 输出拆出的遥测包 */
        packageSearchResult.printPackages(packageSearchResult.getFixedPackage().getSatelliteTime());
        return packageSearchResult;
    }

    /**
     * 获取实时固定遥测包
     */
    private RegularTelemetryPackage getFixedTelemetryPackage() {
        /* 获取对应星固定遥测包的包代号 */
        return new RegularTelemetryPackage(
                this.parseConfig.getTelemetryPlanId(),
                this.satellite, this.insertTime,
                CacheManager.getBPackage(satelliteId, "30"),
                DelayFlagEnum.REALTIME, this.parseConfig.getCanFlag(),
                this.valid, this.parseConfig.getParseParam(),
                this.fixedPackageData);
    }

    /**
     * 遥测包解析
     */
    public List<BPackageData> unpackPackages() {
        /* 定义存储实遥和延遥数据List */
        List<BPackageData> packageDataList = Collections.synchronizedList(new ArrayList<>(20));

        /* 遥测包解析 */
        List<RegularTelemetryPackage> pkgs = this.packageSearchResult.getProcessPackages();
        CountDownLatch countDownLatch = new CountDownLatch(pkgs.size());
        pkgs.forEach(pkg ->
                CachedThreadPoolSingleton.getInstance().execute(() -> {
                    try {
                        BPackageData unpackedData = pkg.unpack();
                        /* 空包直接丢了 */
                        if (unpackedData == null) {
                            return;
                        }
                        packageDataList.add(unpackedData);
                    } catch (Exception e) {
                        log.error("遥测包解析失败！", e);
                    } finally {
                        countDownLatch.countDown();
                    }
                }));
        ThreadUtil.safeAwait(countDownLatch);
        return packageDataList;
    }
}
