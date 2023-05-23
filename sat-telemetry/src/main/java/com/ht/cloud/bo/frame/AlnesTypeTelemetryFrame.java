package com.ht.cloud.bo.frame;

/**
 * @program: sat-manager-cloud
 * @description: 微厘类型的遥测帧
 * @author: JiachengLai
 * @create: 2022-08-25
 **/

import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.pkg.AlnesTypeTelemetryPackage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * 微厘类型的遥测帧 使用此类处理，格式如下：
 * 同步头|主导头|帧数据域|校验和
 */
@Slf4j
@Getter
@Setter
@NoArgsConstructor
public class AlnesTypeTelemetryFrame extends BaseTelemetryFrame {
    private String frame;                                           // 遥测帧数据(hex)
    private String frameBin;                                        // 遥测帧数据(bin)

    /* 遥测帧内容 */
    private String senderId;                                        // 发送节点ID(bin)
    private String channelId;                                       // 虚拟信道id(bin)，固定填‘000001b’；当传输空帧时，填“111111b”
    private String channelCount;                                    // 虚拟信道帧计数(bin)
    private Boolean retransmitFlag;                                 // 回放标志，true-回放帧 false-实时帧

    private String data;                                            // 帧数据域(bin)
    private String checkSum;                                        // 校验和(bin)
    private Boolean valid = true;                                   // 遥测帧是否正确

    /* 其他 */
    private AlnesTypeTelemetryFrame preFrame;                       // 当前遥测帧上帧数据

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime satelliteTime;

    private List<AlnesTypeTelemetryPackage> packages;               // 帧数据域中包含的遥测数据包

    public AlnesTypeTelemetryFrame(TcpDataMessage message) {
        this.satelliteId = message.getSatelliteId();

        /* 设置遥测帧解析配置 */
        this.parseConfig = message.getParseConfig();
        if (ObjectUtil.isNull(this.parseConfig.getFrameInsertTime())) {
            LocalDateTime now = LocalDateTime.now();
            this.parseConfig.setFrameInsertTime(now);
        }
        this.insertTime = parseConfig.getFrameInsertTime();

        /* 获取当前星详情与解析规则 */
        this.satellite = ServiceUtil.getCustomRedisService().getSatellite(satelliteId);
        this.satelliteCnName = this.satellite.getCnName();

        /* 设置帧数据 */
        this.frame = message.getMessage();
        this.frameBin = HexUtil.hex2Bin(frame);

        /* 输出解析日志 */
        log.info("实时遥测：{} 卫星[{}]开始遥测帧解析[{}]", message.getMessage(), this.satelliteCnName, frame);
    }

    @Override
    public void unpack() throws Exception {
        final TimeInterval timer = new TimeInterval();
        timer.start("遥测解析计时");

        /* 校验遥测帧是否重复 */
        if (super.isDuplicated(this.satelliteId, this.frame)) {
            log.info("[{}]遥测帧[{}]重复，已抛弃！", satelliteCnName, frame);
            return;
        }

        this.simpleValidate();

        this.decrypt();

        /* 提取数据 */
        this.extract();

        /* 判断遥测帧连续性，并进行相应操作 */
        this.verifyContinuity();

        /* 提取遥测包 */
        this.packages = extractPackages(this.data);

        /* 输出提取出的遥测包 */
        this.printPackages();

        /* 遥测包解析 */
        timer.start("遥测包解析计时");
        HealthCheckMessageBO frameMessage = this.unpackPackages();
        log.info(String.format("遥测包解析:%s ms", timer.intervalMs("遥测包解析计时")));

        /* 缓存当前帧到Redis，作为下一帧遥测帧的上一帧遥测帧信息 */
        AlnesTypeTelemetryFrame preFrame = this.getPreFrame();
        if (ObjectUtil.isNotNull(preFrame)) {
            // 避免循环引用问题
            preFrame.setPreFrame(null);
        }
        if (this.retransmitFlag) {
            this.cacheDelayedTelemetryFrame(this);
        } else {
            this.cacheTelemetryFrame(this);
        }

        /* 生成自定义参数（全为实时遥测） */
        // timer.start("自定义参数解析计时");
        // ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
        //         false, satelliteTime, parseConfig, null);
        // List<BParamData> customizedParamDatas = this.produceCustomizedParamDatas(this.satellite, paramDataConfig);
        // frameMessage.getParamDataList().addAll(customizedParamDatas);
        // log.info(String.format("生产自定义参数:%s ms", timer.intervalMs("自定义参数解析计时")));

        /* 发送解析后数据到MQ中 */
        timer.start("发送健康判读消息计时");
        this.sendHealthCheckMessage(frameMessage);
        log.info(String.format("发送健康判读:%s ms", timer.intervalMs("发送健康判读消息计时")));

        /* 日志输出 */
        log.info("遥测帧解析耗时:{}ms", timer.intervalMs("遥测解析计时"));
    }

    /**
     * 简单校验遥测帧同步头
     */
    public void simpleValidate() {
        String frameRegex = (String) this.satellite.getTelemetryParseConfig("遥测帧正则", String.class);
        Matcher matcher = RegexUtil.getMatcher(frameRegex, this.frameBin);
        if (!matcher.find()) {
            throw new RuntimeException(String.format("[%s]遥测帧[%s]粗校验失败错误！", satelliteCnName, frame));
        }
        this.frameBin = matcher.group();
    }

    /**
     * 遥测帧解扰（除了同步头外其他所有字段都需要解扰）
     */
    public void decrypt() {
        String decryptDataHeaderRegex = (String) this.satellite.getTelemetryParseConfig("解扰遥测帧帧头正则", String.class);
        if (RegexUtil.test(this.frameBin, decryptDataHeaderRegex)) {
            return;
        }

        String header = this.frameBin.substring(0, 32);
        String data = this.frameBin.substring(32);

        /* 数据解扰 */
        // 设置移位寄存器初始值
        String[] registerStatus = this.satellite.getTelemetryParseConfig("初始移位寄存器", String.class).toString().split(",");
        LinkedList<Integer> register = new LinkedList<>();
        for (String status : registerStatus) {
            register.offer(Integer.parseInt(status));
        }
        // 生成异或随机多项式
        String polynomial = (String) this.satellite.getTelemetryParseConfig("伪随机数序列多项式", String.class);
        String xorBin = new PRBSHandler(polynomial, register).produce(data.length());
        // 数据解扰
        this.frameBin = header + StrUtil.padPre(new BigInteger(data, 2).xor(new BigInteger(xorBin, 2)).toString(2), data.length(), "0");
    }

    public void extract() {
        String frameRegex = (String) this.satellite.getTelemetryParseConfig("解扰遥测帧正则", String.class);
        Matcher matcher = RegexUtil.getMatcher(frameRegex, this.frameBin);
        if (!matcher.find()) {
            throw new RuntimeException(String.format("[%s]遥测帧[%s]格式错误！", satelliteCnName, frame));
        }
        this.frameBin = matcher.group();
        this.senderId = matcher.group(3);
        this.channelId = matcher.group(4);
        this.channelCount = matcher.group(5);
        this.retransmitFlag = "1".equals(matcher.group(6));
        this.data = matcher.group(11);
        this.checkSum = matcher.group(12);
    }

    @Override
    public void verifyContinuity() {
        this.frameCount = HexUtil.bin2Int(this.channelCount);
        Object preFrameJson;
        if (retransmitFlag) {
            preFrameJson = super.getDelayTelemetryFrame(this.satelliteId);
        } else {
            preFrameJson = super.getTelemetryFrame(this.satelliteId);
        }
        if (ObjectUtil.isNull(preFrameJson)) {
            return;
        }
        this.preFrame = JacksonUtil.parseObject(preFrameJson, AlnesTypeTelemetryFrame.class);
        /* 计算帧计数循环最大值 */
        int circleNum = 2 << (this.channelCount.length() - 1);
        /* 判断遥测帧是否连续 */
        if (CalculateUtil.circleAdd(this.preFrame.getFrameCount(), 1, circleNum) == this.frameCount) {
            return;
        }
        this.preFrame = null;
    }

    /**
     * 从帧数据域里提取遥测包
     */
    @SuppressWarnings("unchecked")
    public List<AlnesTypeTelemetryPackage> extractPackages(String data) {
        String mPduHeader = data.substring(0, 16);
        String mPduData = data.substring(16);

        /* 获取第一个整包首字节位置(0-1007) */
        int firstPkgDataByteIndex = HexUtil.bin2Int(mPduHeader.substring(5));
        if (firstPkgDataByteIndex < 0 || firstPkgDataByteIndex > 1007) {
            log.info("[{}]遥测帧[{}]第一整包指针值错误[{}]！", satelliteCnName, frame, firstPkgDataByteIndex);
            return new ArrayList<>();
        }

        /* 组装上一包数据 */
        List<AlnesTypeTelemetryPackage> packages = new ArrayList<>();
        if (ObjectUtil.isNotNull(preFrame)) {
            String leftData = preFrame.getLeftData();
            if (StrUtil.isNotEmpty(leftData)) {
                int firstPkgDataBitIndex = firstPkgDataByteIndex << 3;
                String pkgData = leftData + mPduData.substring(0, firstPkgDataBitIndex);
                mPduData = mPduData.substring(firstPkgDataBitIndex);
                packages.addAll((List<AlnesTypeTelemetryPackage>) AlnesTypeTelemetryPackage.extract(this, pkgData)[0]);
            }
        }

        /* 平台遥测信息提取 */
        String pkgRegex = (String) this.satellite.getTelemetryParseConfig("遥测包包头正则", String.class);
        Matcher matcher = RegexUtil.getMatcher(pkgRegex, mPduData);
        // 寻找平台遥测信息包包头
        List<Integer> pkgStartIndexList = new ArrayList<>();
        while (matcher.find()) {
            pkgStartIndexList.add(matcher.start());
        }
        // 无平台遥测包直接返回
        if (pkgStartIndexList.size() == 0) {
            this.leftData = "";
            return packages;
        }
        // 开始拆分并解析平台遥测包
        for (int i = 0, len = pkgStartIndexList.size(); i < len; i++) {
            String tempData;
            if (i == len - 1) {
                tempData = mPduData.substring(pkgStartIndexList.get(i));
            } else {
                tempData = mPduData.substring(pkgStartIndexList.get(i), pkgStartIndexList.get(i + 1));
            }
            Object[] extract = AlnesTypeTelemetryPackage.extract(this, tempData);
            packages.addAll((List<AlnesTypeTelemetryPackage>) extract[0]);
            this.leftData = (String) extract[1];
        }
        return packages;
    }

    @Override
    public void printPackages() {
        List<String> pkgDescList = this.packages.stream()
                .map(e -> (e.getDelayFlag() ? "延时" : "实时") + e.getPkg().getPkgDesc())
                .collect(Collectors.toList());
        log.info("卫星[{}]拆包成功，共拆出[{}]个包：{}", this.satelliteCnName, pkgDescList.size(), pkgDescList);
    }

    /**
     * 遥测包解析
     */
    @Override
    public HealthCheckMessageBO unpackPackages() {
        /* 定义存储实遥和延遥数据List */
        List<BPackageData> packageDataList = Collections.synchronizedList(new ArrayList<>());
        List<BPackageData> delayedPackageDataList = Collections.synchronizedList(new ArrayList<>());

        /* 获取解析配置 */
        LocalDateTime frameInsertTime = parseConfig.getFrameInsertTime();
        Long telemetryPlanId = parseConfig.getTelemetryPlanId();

        /* 遥测包解析 */
        CountDownLatch countDownLatch = new CountDownLatch(this.packages.size());
        this.packages.forEach(pkg -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                boolean delayed = pkg.getDelayFlag();
                // 解析普通包
                try {
                    BPackageData unpackedData = pkg.unpack(frameInsertTime);
                    /* 空包直接丢了 */
                    if (ObjectUtil.isNotNull(unpackedData)) {
                        if (delayed) {
                            delayedPackageDataList.add(unpackedData);
                        } else {
                            packageDataList.add(unpackedData);
                        }
                    }
                } catch (Exception e) {
                    log.error("遥测包解析失败！", e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        });
        try {
            countDownLatch.await();
        } catch (Exception e) {
            e.printStackTrace();
        }

        /* 获取当前帧星时 */
        this.satelliteTime = this.retransmitFlag ?
                ServiceUtil.getCustomRedisService().getDelayedSatelliteTime(satelliteId) :
                ServiceUtil.getCustomRedisService().getSatelliteTime(satelliteId);

        /* 生产BFrameData */
        IRedisService redisService = ServiceUtil.serviceUtil.redisService;
        String hashKey = this.retransmitFlag ? "delayedSatelliteTimeCount" : "satelliteTimeCount";
        Object cachedFrameSatTime = redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), hashKey);
        String currentSatTime = DateUtil.format(this.satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS");
        if (ObjectUtil.isNotNull(cachedFrameSatTime)) {
            String[] split = cachedFrameSatTime.toString().split("_");
            if (currentSatTime.equals(split[0])) {
                /* 如果存在星时重复帧 */
                int count = Integer.parseInt(split[1]);
                this.satelliteTime = this.satelliteTime.plusNanos(count * 1000000L);// 若帧星时重复+n ms
                cachedFrameSatTime = currentSatTime + "_" + (++count);
                redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), hashKey, cachedFrameSatTime);
                log.info("遥测帧星时重复+1ms，原来{},现在{}", currentSatTime, DateUtil.format(this.satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"));
            } else {
                /* 如果不存在星时重复帧 */
                log.info("遥测帧星时不重复，原来{},现在{}", cachedFrameSatTime, currentSatTime + "_1");
                redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), hashKey, currentSatTime + "_1");
            }
        } else {
            /* 如果不存在重复星时帧 */
            log.info("遥测帧星时缓存值为空！");
            redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), hashKey, currentSatTime + "_1");
        }

        BFrameData frameData = new BFrameData();
        frameData.setFrameData(this.frame);
        frameData.setDelayFlag(this.retransmitFlag ? 2 : 1);
        frameData.setSatelliteTime(this.satelliteTime);
        frameData.setInsertTime(frameInsertTime);
        frameData.setSatelliteId(this.satelliteId);
        frameData.setValidFlag(valid);
        frameData.setTaskId(telemetryPlanId);
        frameData.setFrameCount(frameCount);


        /* 组装FrameMessageBO */
        HealthCheckMessageBO frameMsg = new HealthCheckMessageBO();
        frameMsg.setSatelliteId(this.satelliteId);
        frameMsg.setPackageDataList(packageDataList);
        frameMsg.setDelayedPackageDataList(delayedPackageDataList);
        frameMsg.setSatelliteTime(this.satelliteTime);
        frameMsg.setFrameInsertTime(frameInsertTime);
        frameMsg.setParseConfig(parseConfig);
        frameMsg.setFrameData(frameData);
        return frameMsg;
    }
}
