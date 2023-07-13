package com.ht.cloud.dataHandler;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.io.FastByteBuffer;
import cn.hutool.core.io.checksum.crc16.CRC16CCITTFalse;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.FixChannelConfig;
import com.ht.cloud.bo.FixChannelData;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.entity.BDataTransmissionFrameLog;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.enums.HandleTypeEnum;
import com.ht.cloud.utils.*;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 实时/文件 数传数据解析类
 * @author: JiachengLai
 * @create: 2021-11-10
 **/

@Slf4j
@Getter
@Setter
public class DataTransmissionDataHandler extends BaseDataTransmissionDataHandler {
    /**
     * 数传文件输出路径
     */
    private String outputPath;

    /**
     * key: 虚拟信道标识符
     * value：虚拟信道标识符名称
     */
    private Map<String, String> virtualChannelCodeNameMap;

    /**
     * key: 虚拟信道标识符
     * value：BufferedOutputStream对应数传产出数据的输出流
     */
    private Map<String, BufferedOutputStream> virtualChannelOutputStreamMap;

    /**
     * 各虚拟信道上一帧的值
     */
    private Map<String, DataTransmissionFrame> virtualChannelFrameMap;

    /**
     * 各虚拟信道上一连续帧的值
     */
    private Map<String, DataTransmissionFrame[]> virtualChannelContinuousFrameMap;

    /**
     * 数传数据帧质量信息（仅校验CRC和固定位）
     */
    private FrameQualityInfo frameQualityInfo = new FrameQualityInfo();

    /**
     * 各虚拟信道帧质量信息（校验帧连续性）
     */
    private Map<String, VirtualChannelQualityInfo> virtualChannelQualityInfoMap;

    /**
     * 数传帧长度
     */
    private Integer frameLength;

    /**
     * 虚拟信道计数最大值
     */
    private Long virtualChannelCountMaxValue;

    /**
     * 虚拟信道计数最大值
     */
    private Long frameCount = 0L;

    /**
     * 数传帧数据域起始字节
     */
    private Integer dataByteStart;

    /**
     * 数传帧数据域结束字节
     */
    private Integer dataByteEnd;

    /**
     * 虚拟信道帧连续性日志
     */
    private List<BDataTransmissionFrameLog> frameLogs = new ArrayList<>();

    /**
     * 虚拟信道帧连续性日志计数
     */
    private Long logCount = 0L;

    /**
     * 解析数传文件此字段才有值
     */
    private String datFilePath;

    public DataTransmissionDataHandler(Long satelliteId, Long taskId, String outputPath) {
        super(satelliteId, taskId);
        this.outputPath = outputPath;
        this.datFilePath = String.format("实时数传_%s", DateUtil.format(LocalDateTime.now(), "yyyyMMddHHmmss"));
        this.init();
    }

    public DataTransmissionDataHandler(Long satelliteId, Long taskId, String datFilePath, String outputPath) {
        super(satelliteId, taskId);
        this.outputPath = outputPath;
        this.datFilePath = datFilePath;
        this.init();
    }

    /**
     * 开始处理数传文件
     */
    public void init() {
        this.initVirtualChannelCodeNameMap();
        this.initOutputEnvironment();
        this.initVirtualChannelFrameMap();
        this.initVirtualContinuousChannelFrameMap();
        this.initVirtualChannelQualityInfoMap();

        /* 获取帧长 */
        this.frameLength = Integer.parseInt(super.frameLengthConfig.getHandleDetail());

        /* 虚拟信道帧计数最大值 */
        Integer frameCountConfigBitLength = super.virtualChannelFrameCountConfig.getBitLength();
        this.virtualChannelCountMaxValue = (long) (Math.pow(2, frameCountConfigBitLength) - 1);

        /* 读取文件 */
        this.dataByteStart = super.effectiveDataConfig.getBitOffset() >> 3;
        this.dataByteEnd = dataByteStart + (super.effectiveDataConfig.getBitLength() >> 3);
    }

    /**
     * 初始化数传文件输出环境（包含输出目录创建、各虚拟信道数据的输出流）
     */
    public void initOutputEnvironment() {
        /* 创建数传产物数据输出文件夹 */
        File outputFolder = new File(this.outputPath);
        if (!outputFolder.exists()) {
            log.info("检测到数传任务{}输出文件夹不存在，已创建输出文件夹{}", super.dataTransmissionTaskId, this.outputPath);
            outputFolder.mkdirs();
        }

        /* 为数传各虚拟信道产物数据各自分配文件输出流 */
        this.virtualChannelOutputStreamMap = new HashMap<>();
        this.virtualChannelCodeNameMap.forEach((virtualChannel, virtualChannelName) -> {
            try {
                File outputFile = new File(this.outputPath + virtualChannelName + ".dat");
                if (!outputFile.exists()) {
                    outputFile.createNewFile();
                }
                this.virtualChannelOutputStreamMap.put(virtualChannel, new BufferedOutputStream(new FileOutputStream(outputFile)));
            } catch (Exception e) {
                log.error("数传文件创建最终产物文件失败！", e);
            }
        });
    }

    /**
     * 初始化 key-虚拟信道标识符 value-虚拟信道标识符名称的Map
     */
    private void initVirtualChannelCodeNameMap() {
        this.virtualChannelCodeNameMap = JacksonUtil.parseObject(super.virtualChannelConfig.getHandleDetail(), HashMap.class);
    }

    public void initVirtualChannelFrameMap() {
        this.virtualChannelFrameMap = new HashMap<>();
        this.virtualChannelCodeNameMap.forEach((virtualChannel, virtualChannelName) -> {
            this.virtualChannelFrameMap.put(virtualChannel, null);
        });
    }

    public void initVirtualContinuousChannelFrameMap() {
        this.virtualChannelContinuousFrameMap = new HashMap<>();
        this.virtualChannelCodeNameMap.forEach((virtualChannel, virtualChannelName) -> {
            this.virtualChannelContinuousFrameMap.put(virtualChannel, new DataTransmissionFrame[]{null, null});
        });
    }

    public void initVirtualChannelQualityInfoMap() {
        this.virtualChannelQualityInfoMap = new HashMap<>();
        this.virtualChannelCodeNameMap.forEach((virtualChannel, virtualChannelName) -> {
            this.virtualChannelQualityInfoMap.put(virtualChannel, new VirtualChannelQualityInfo());
        });
    }

    /**
     * 开始数传文件处理
     */
    public void handleFrame(byte[] buf) throws Exception {
        ++frameCount;
        frameQualityInfo.increaseTotalCount();

        /* 获取虚拟信道标识 */
        String virtualChannel = ByteUtil.getBits(buf, super.virtualChannelConfig.getBitOffset(), super.virtualChannelConfig.getBitLength());

        /* 判断这个虚拟信道是否存在 */
        if (ObjectUtil.isNull(this.virtualChannelCodeNameMap.get(virtualChannel))) {
            return;
        }

        /* 校验固定位 */
        Boolean isValid = this.checkFixedValue(buf);
        if (!isValid) {
            log.info("数传任务{},第{}帧固定值校验失败！", super.dataTransmissionTaskId, frameCount);
            frameQualityInfo.increaseErrorCount();
            return;
        }

        /* 校验CRC */
        if (!"000001".equals(virtualChannel)) {
            isValid = this.validateErrorControlCode(buf);
            if (!isValid) {
                log.info("数传任务{},第{}帧差错控制域校验失败！", super.dataTransmissionTaskId, frameCount);
                frameQualityInfo.increaseErrorCount();
                return;
            }
        }

        /* 增加正确帧计数 */
        frameQualityInfo.increaseRightCount();

        /* 虚拟信道计数 */
        long virtualChannelFrameCount = Long.parseLong(ByteUtil.getBits(buf, super.virtualChannelFrameCountConfig.getBitOffset(), super.virtualChannelFrameCountConfig.getBitLength()), 2);

        /* 获取回放标识 */
        int playbackSign = Integer.parseInt(ByteUtil.getBits(buf, super.playbackFlagConfig.getBitOffset(), super.playbackFlagConfig.getBitLength()), 2);

        /* 获取回放地址 */
        String playbackAddress = null;
        if (ObjectUtil.isNotNull(super.playbackAddressConfig)) {
            Integer playbackAddressBitOffset = super.playbackAddressConfig.getBitOffset();
            Integer playbackAddressBitLength = super.playbackAddressConfig.getBitLength();
            playbackAddress = HexUtil.bytesToHex(ByteUtil.getBytes(buf, playbackAddressBitOffset >> 3, (playbackAddressBitOffset + playbackAddressBitLength) >> 3));
        }

        /* 生成当前帧对象 */
        DataTransmissionFrame currentFrame = new DataTransmissionFrame();
        currentFrame.setVirtualChannel(virtualChannel);
        currentFrame.setFrameCount(virtualChannelFrameCount);
        currentFrame.setPlayBackFlag(playbackSign);
        currentFrame.setPlayBackAddress(playbackAddress);
        currentFrame.setFrameData(buf);
        currentFrame.setSatelliteId(super.satelliteId);

        /* 判断连续性 */
        DataTransmissionFrame preFrame = this.virtualChannelFrameMap.get(virtualChannel);
        /* 帧连续性校验 */
        DataTransmissionFrame[] continuousFrameArr = this.virtualChannelContinuousFrameMap.get(virtualChannel);
        /* 若无首帧，则记录 */
        if (ObjectUtil.isNull(continuousFrameArr[0])) {
            continuousFrameArr[0] = currentFrame;
            continuousFrameArr[1] = null;
        }
        if (preFrame == null) {
            this.virtualChannelQualityInfoMap.get(virtualChannel).increaseRightCount();
        } else {
            if (currentFrame.getFrameCount() == CalculateUtil.circleAdd(preFrame.getFrameCount(), 1, virtualChannelCountMaxValue)) {
                /* 帧连续 */
                // 记录当前连续帧
                continuousFrameArr[1] = currentFrame;
                // log.info("虚拟信道{},帧计数 {}->{} ，连续...", virtualChannel, preFrameCount, currentFrameCount);
                this.virtualChannelQualityInfoMap.get(virtualChannel).increaseRightCount();
            } else {
                /* 帧不连续 */
                if (ObjectUtil.isNotNull(continuousFrameArr[0])) {
                    /* 记录连续帧后，清空已记录连续帧 */
                    if (ObjectUtil.isNull(continuousFrameArr[1])) {
                        continuousFrameArr[1] = continuousFrameArr[0];
                    }

                    // 记录连续帧
                    BDataTransmissionFrameLog continuousFrameLog = new BDataTransmissionFrameLog();
                    continuousFrameLog.setVirtualChannelCode(virtualChannel);
                    continuousFrameLog.setVirtualChannelName(this.virtualChannelCodeNameMap.get(virtualChannel));
                    Long continuousPreFrameCount = continuousFrameArr[0].getFrameCount();
                    Long continuousNextFrameCount = continuousFrameArr[1].getFrameCount();
                    continuousFrameLog.setPreFrameCount(continuousPreFrameCount);
                    continuousFrameLog.setNextFrameCount(continuousNextFrameCount);
                    continuousFrameLog.setPreFrameAddress(continuousFrameArr[0].getPlayBackAddress());
                    continuousFrameLog.setNextFrameAddress(continuousFrameArr[1].getPlayBackAddress());
                    continuousFrameLog.setInsertTime(LocalDateTime.now());
                    continuousFrameLog.setRetransmitFlag(false);
                    continuousFrameLog.setRetransmitTime(null);
                    long continuousDValue;
                    if (continuousNextFrameCount >= continuousPreFrameCount) {
                        continuousDValue = continuousNextFrameCount - continuousPreFrameCount + 1;
                    } else {
                        continuousDValue = continuousNextFrameCount + virtualChannelCountMaxValue - continuousPreFrameCount + 1;
                    }
                    continuousFrameLog.setFrameCountDifferentValue(continuousDValue);
                    continuousFrameLog.setSort(++logCount);
                    continuousFrameLog.setDataTransmissionTaskId(super.dataTransmissionTaskId);
                    continuousFrameLog.setType(1);
                    continuousFrameLog.setDatFilePath(this.datFilePath);
                    frameLogs.add(continuousFrameLog);
                    // 清空已记录连续帧
                    continuousFrameArr[0] = null;
                    continuousFrameArr[1] = null;
                }

                /* 获取帧不连续的日志对象 */
                BDataTransmissionFrameLog frameLog = this.getDiscontinuousFrameLog(preFrame, currentFrame);
                if (ObjectUtil.isNotNull(frameLog)) {
                    this.virtualChannelQualityInfoMap.get(virtualChannel).increaseErrorCount(frameLog.getFrameCountDifferentValue());
                    frameLogs.add(frameLog);
                    log.info("虚拟信道{},帧计数 {}->{} ，不连续...", virtualChannel, frameLog.getPreFrameCount(), frameLog.getNextFrameCount());
                }
            }

            /* 突然不连续，将当前帧作为连续帧的第一帧 */
            if (ObjectUtil.isNull(continuousFrameArr[0])) {
                continuousFrameArr[0] = currentFrame;
                continuousFrameArr[1] = null;
            }
        }
        this.virtualChannelFrameMap.put(virtualChannel, currentFrame);

        /* 数据分组 */
        byte[] dataByte = Arrays.copyOfRange(buf, dataByteStart, dataByteEnd);

        this.classifyFrame(virtualChannel, dataByte);
    }

    /**
     * 获取不连续帧的 BDataTransmissionFrameLog
     */
    private BDataTransmissionFrameLog getDiscontinuousFrameLog(DataTransmissionFrame preFrame, DataTransmissionFrame currentFrame) {
        long dValue;
        String virtualChannel = currentFrame.getVirtualChannel();
        String preAddress = preFrame.getPlayBackAddress();
        String currentAddress = currentFrame.getPlayBackAddress();
        Long preFrameCount = preFrame.getFrameCount();
        Long currentFrameCount = currentFrame.getFrameCount();

        BDataTransmissionFrameLog frameLog = new BDataTransmissionFrameLog();
        frameLog.setVirtualChannelCode(virtualChannel);
        frameLog.setVirtualChannelName(this.virtualChannelCodeNameMap.get(virtualChannel));
        frameLog.setPreFrameCount(preFrameCount);
        frameLog.setNextFrameCount(currentFrameCount);
        frameLog.setPreFrameAddress(preAddress);
        frameLog.setNextFrameAddress(currentAddress);
        frameLog.setInsertTime(LocalDateTime.now());
        frameLog.setRetransmitFlag(false);
        frameLog.setSort(++logCount);
        frameLog.setDataTransmissionTaskId(super.dataTransmissionTaskId);
        frameLog.setType(2);
        frameLog.setDatFilePath(this.datFilePath);

        /* 计算前后两问题帧之间的序号差 */
        if (currentFrameCount >= preFrameCount) {
            dValue = currentFrameCount - preFrameCount - 1;
            // 如果 current>previous 跳帧
            if ("空帧".equals(this.virtualChannelCodeNameMap.get(virtualChannel))) {
                if (dValue > 100000) {
                    // 空帧 且 帧序号差值大于10万，设为错误帧
                    frameLog.setType(3);
                }
            } else {
                // 一个帧地址可以存64帧
                long maxDValue = (Math.abs(Long.parseLong(preAddress, 16) - Long.parseLong(currentAddress, 16)) + 1) << 6;

                if (dValue > maxDValue) {
                    // 如果帧计数差值>理论最大差值，设为错误帧
                    frameLog.setType(3);
                }
            }
            frameLog.setNextFrameCount(currentFrameCount);
            frameLog.setFrameCountDifferentValue(dValue);
        } else {
            dValue = Math.abs(currentFrameCount - preFrameCount - 1);
            long maxDValue = (Math.abs(Long.parseLong(preAddress, 16) - Long.parseLong(currentAddress, 16)) + 1) << 6;

            if (dValue > maxDValue) {
                // 如果帧计数差值>理论最大差值，考虑是复位
                long resetDValue = currentFrameCount;

                if (resetDValue > maxDValue) {
                    // 如果当成复位处理，依旧 帧计数差值>理论最大差值
                    frameLog.setType(3);
                } else {
                    // 如果当成复位处理，符合条件
                    preFrameCount = 0L;
                    dValue = resetDValue;
                    frameLog.setPreFrameCount(preFrameCount);
                }
            } else {
                // 如果帧计数差值>理论最大差值，考虑为正常缺帧
            }
            frameLog.setFrameCountDifferentValue(dValue);
        }

        return frameLog;
    }

    public void handleFile() throws Exception {
        String sysTempDir = System.getProperty("java.io.tmpdir") + File.separator;
        String tempFilePath = sysTempDir + IdUtil.fastSimpleUUID() + ".dat";
        try {
            this.fastExtract(this.satelliteId, this.datFilePath, tempFilePath);

            BufferedInputStream bufferedInputStream = new BufferedInputStream(new FileInputStream(tempFilePath));
            byte[] buf = new byte[this.frameLength];
            while (bufferedInputStream.read(buf) != -1) {
                this.handleFrame(buf);
            }
            bufferedInputStream.close();
            this.finish();
            this.fixChannelData();
        } finally {
            /* 删除临时文件 */
            new File(tempFilePath).delete();
            log.info("数传文件{}处理过程中临时文件已删除！", this.datFilePath);
        }
    }

    private void fixSubChannelData(String hexData ,String subChannel, BufferedOutputStream bos, FixChannelConfig fixConfig, FixChannelData fixChannelData){
        AtomicLong successCount = new AtomicLong(0),errorCount  = new AtomicLong(0);
        List<String> channelDataList = RegexUtil.getAll(fixConfig.getRegexp(),hexData);
        channelDataList.forEach(channelData->{
            try {
                String week = channelData.substring(fixConfig.getTimeWeekStart(),fixConfig.getTimeWeekEnd()),
                        second = channelData.substring(fixConfig.getTimeSecondStart(),fixConfig.getTimeSecondEnd());
                LocalDateTime  checkTime = DateUtil.getGPSTime(Integer.parseInt(week, 16), Long.parseLong(second, 16));
                Long betweenMinutes  = Math.abs(LocalDateTimeUtil.between(checkTime, dataTransmissionTask.getScheduledStartTime(), ChronoUnit.MINUTES));
                if(betweenMinutes <= fixChannelData.getTimeInterval()){
                    bos.write(HexUtil.hexToBytes(channelData));
                    successCount.incrementAndGet();
                }else{
                    errorCount.incrementAndGet();
//                                            log.info("{}错误的数据@@{},时间@@{} ",subChannel,channelData,LocalDateTimeUtil.formatNormal(checkTime));
                }
            } catch (Exception e) {
                errorCount.incrementAndGet();
//                                        log.error( "{} @@ 时间解析错误 ： {}",subChannel,e.getMessage());
            }
        });
        log.info("{}统计 正确@@{},丢弃@@{} ",subChannel,successCount.get(),errorCount.get());

    }

    private void startFixSubChannelData(String subChannel, File channelFile, BufferedOutputStream bos, FixChannelConfig channelConfig, FixChannelData fixChannelData) throws Exception {
        StringBuilder dataBuffer = new StringBuilder();
        AtomicLong totalCount  = new AtomicLong(0);
        int frameHeaderLen = channelConfig.getHeader().length()/2;
        BufferedInputStream inputStream = new BufferedInputStream(new FileInputStream(channelFile));
        byte[] dataBuf = new byte[channelConfig.getHeaderSize()+ frameHeaderLen];
        byte[] headerBuf = HexUtil.hexToBytes(channelConfig.getHeader());
        byte[] restBuf = new byte[]{};
        while (inputStream.read(dataBuf) != -1) {
            int matchedHeaderCount = 0; // 符合头计数
            dataBuf = ArrayUtil.addAll(restBuf, dataBuf);
            int dataBufLen = dataBuf.length;
            restBuf = new byte[]{};
            for (int handleIndex = 0; handleIndex < dataBufLen; handleIndex++) {
                /* 如果还在寻找帧头 */
                if (matchedHeaderCount != frameHeaderLen) {
                    /* 如果剩余的数据不够存放一个头了，直接数据留给下一帧 */
                    if ((dataBufLen - handleIndex) < frameHeaderLen) {
                        restBuf = Arrays.copyOfRange(dataBuf, handleIndex, dataBufLen);
                        // log.info("剩余数据不够存放帧头：{}", HexUtil.bytesToHex(restBuf));
                        break;
                    }
                    /* 帧头匹配 */
                    if (dataBuf[handleIndex] == headerBuf[matchedHeaderCount]) {
                        /* 匹配成功+1，直到匹配完全 */
                        matchedHeaderCount++;
                        if (matchedHeaderCount != frameHeaderLen) {
                            continue;
                        }
                    } else {
                        /* 但凡匹配失败，置0 */
                        matchedHeaderCount = 0;
                        continue;
                    }
                }
                /* 已经找到帧头了，查看剩余长度 */
                int remainingDataLen = dataBufLen - handleIndex;
                if (remainingDataLen >= channelConfig.getHeaderSize()) {
                    /* 剩余长度足够存放数据域 */
                    String channelData = channelConfig.getHeader() + HexUtil.bytesToHex(Arrays.copyOfRange(dataBuf, handleIndex + 1, handleIndex + 1 + channelConfig.getHeaderSize()));
                    dataBuffer.append(channelData);
                    totalCount.incrementAndGet();
                    if(totalCount.get() > channelConfig.getBatchSize()){
                        log.info("开始处理{} {}",subChannel,totalCount.get());
                        totalCount.set(0);
                        fixSubChannelData(dataBuffer.toString(),subChannel,bos,channelConfig,fixChannelData);
                        dataBuffer.setLength(0);
                    }
                    handleIndex = handleIndex + channelConfig.getHeaderSize();
                    matchedHeaderCount = 0;
                    continue;
                } else {
                    /* 剩余长度不够存放数据域，直接把当前数据留给下次读文件 */
                    restBuf = Arrays.copyOfRange(dataBuf, handleIndex - frameHeaderLen + 1, dataBufLen);
                    // log.info("数据{}留给下一帧", HexUtil.bytesToHex(restBuf));
                    break;
                }
            }
        }
        if(totalCount.get() > 0){
            log.info("开始处理{} {}",subChannel,totalCount.get());
            totalCount.set(0);
            fixSubChannelData(dataBuffer.toString(),subChannel,bos,channelConfig,fixChannelData);
            dataBuffer.setLength(0);
        }
    }

    /**
     * 修复错误数据
     */
    private void fixChannelData(){
        /*    判断是否需要修复错误数据  */
        List<FixChannelData> fixChannelList =   JacksonUtil.jsonToList(ServiceUtil.serviceUtil.enumerateService.getValue("FIX_CHANNEL_DATA_LIST"), FixChannelData.class);
        if(CollectionUtil.isNotEmpty(fixChannelList)){
            Map<Long,FixChannelData>  fixChannelDataMap =  fixChannelList.stream().collect(Collectors.toMap(item->item.getSatelliteId(),item->item));
            FixChannelData fixChannelData = fixChannelDataMap.get(satelliteId);
            if(ObjectUtil.isNotNull(fixChannelData)){
                fixChannelData.getFixChannel().forEach((fixChannel,fixInfo)->{
                    File oldFile = new File(outputPath + fixChannel+".dat"),newFile = new File(outputPath+"fix_"+fixChannel+".dat");
                    /* 文件太小不做操作 */
                    if(oldFile.length() > 1){
                        try {
                            if(newFile.exists()){
                                newFile.delete();
                            }
                            newFile.createNewFile();
                            log.info("开始修复【{}}】",fixChannel);
                            BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(newFile, true));
                            StringBuilder regexpBuilder = new StringBuilder();
                            Map<String,AtomicLong> successCountMap = new HashMap<>(),errorCountMap = new HashMap<>();
                            fixInfo.getFixConfig().forEach((regexpHeader,fixConfig)->{
                                regexpBuilder.append("(").append(fixConfig.getRegexp()).append(")|");
                                successCountMap.put(fixConfig.getSubChannel(),new AtomicLong(0));
                                errorCountMap.put(fixConfig.getSubChannel(),new AtomicLong(0));
                            });
                            String regexp = regexpBuilder.substring(0,regexpBuilder.length()-1);
                            byte[] buffer = new byte[10240];
                            StringBuilder cacheBuf = new StringBuilder();
                            BufferedInputStream inputStream = new BufferedInputStream(new FileInputStream(oldFile));
                            while (inputStream.read(buffer) != -1) {
                                String bufferHex = HexUtil.bytesToHex(buffer);
                                cacheBuf.append(bufferHex);
                                Matcher matcher = RegexUtil.getMatcher(regexp, cacheBuf.toString());
                                int lastEnd = -1;
                                while (matcher.find()) {
                                    String channelData = matcher.group();
                                    lastEnd = matcher.end();
                                    fixInfo.getFixConfig().forEach((regexpHeader,fixConfig)->{
                                        if(channelData.startsWith(regexpHeader)){
                                            try {
                                                String week = channelData.substring(fixConfig.getTimeWeekStart(),fixConfig.getTimeWeekEnd()),
                                                        second = channelData.substring(fixConfig.getTimeSecondStart(),fixConfig.getTimeSecondEnd());
                                                LocalDateTime  checkTime = DateUtil.getGPSTime(Integer.parseInt(week, 16), Long.parseLong(second, 16));
                                                Long betweenMinutes  = Math.abs(LocalDateTimeUtil.between(checkTime, dataTransmissionTask.getScheduledStartTime(), ChronoUnit.MINUTES));
                                                if(betweenMinutes <= fixChannelData.getTimeInterval()){
                                                    bos.write(HexUtil.hexToBytes(channelData));
                                                    successCountMap .get(fixConfig.getSubChannel()).incrementAndGet();
                                                }else{
                                                    errorCountMap.get(fixConfig.getSubChannel()).incrementAndGet();
//                                                    log.info("{}错误@@{},时间@@{} ",fixChannel,channelData,LocalDateTimeUtil.formatNormal(checkTime));
                                                }
                                            } catch (Exception e) {
                                                errorCountMap.get(fixConfig.getSubChannel()).incrementAndGet();
                                        log.error( "{} @@ 时间解析错误 ： {}",fixChannel,e.getMessage());
                                            }
                                        }
                                    });
                                }
                                if(lastEnd > 0){
                                    cacheBuf.delete(0,lastEnd);
                                }
                                buffer = new byte[10240];
                            }
                            inputStream.close();
                            bos.flush();
                            bos.close();
                            fixInfo.getFixConfig().forEach((regexpHeader,fixConfig)->{
                                regexpBuilder.append(regexpHeader).append("|");
                                log.info("{}统计 正确@@{},丢弃@@{} ",fixConfig.getSubChannel(),successCountMap.get(fixConfig.getSubChannel()).get(),errorCountMap.get(fixConfig.getSubChannel()).get());
                            });
                        }catch (Exception e) {
                            log.info(e.getMessage(),e);
                        }
                        log.info("{} 修复完成，移除修复文件{}",fixChannel,newFile.getName());
                        oldFile.delete();
                        newFile.renameTo(oldFile);
                    }
                });
            }
        }
    }


    /**
     * 结束数传数据解析
     */
    public void finish() {
        /* 最后一帧，记录最后连续的帧 */
        for (Map.Entry<String, DataTransmissionFrame[]> entry : this.virtualChannelContinuousFrameMap.entrySet()) {
            String virtualChannel = entry.getKey();
            DataTransmissionFrame[] continuousFrameArr = entry.getValue();
            if (ObjectUtil.isNotNull(continuousFrameArr[0])) {
                if (ObjectUtil.isNull(continuousFrameArr[1])) {
                    continuousFrameArr[1] = continuousFrameArr[0];
                }
                // 记录连续帧
                BDataTransmissionFrameLog continuousFrameLog = new BDataTransmissionFrameLog();
                continuousFrameLog.setVirtualChannelCode(virtualChannel);
                continuousFrameLog.setVirtualChannelName(this.virtualChannelCodeNameMap.get(virtualChannel));
                Long continuousPreFrameCount = continuousFrameArr[0].getFrameCount();
                Long continuousNextFrameCount = continuousFrameArr[1].getFrameCount();
                continuousFrameLog.setPreFrameCount(continuousPreFrameCount);
                continuousFrameLog.setNextFrameCount(continuousNextFrameCount);
                continuousFrameLog.setPreFrameAddress(continuousFrameArr[0].getPlayBackAddress());
                continuousFrameLog.setNextFrameAddress(continuousFrameArr[1].getPlayBackAddress());
                continuousFrameLog.setInsertTime(LocalDateTime.now());
                continuousFrameLog.setRetransmitFlag(false);
                continuousFrameLog.setRetransmitTime(null);
                long continuousDValue;
                if (continuousNextFrameCount >= continuousPreFrameCount) {
                    continuousDValue = continuousNextFrameCount - continuousPreFrameCount + 1;
                } else {
                    continuousDValue = continuousNextFrameCount + virtualChannelCountMaxValue - continuousPreFrameCount + 1;
                }
                continuousFrameLog.setFrameCountDifferentValue(continuousDValue);
                continuousFrameLog.setSort(++logCount);
                continuousFrameLog.setDataTransmissionTaskId(super.dataTransmissionTaskId);
                continuousFrameLog.setType(1);
                continuousFrameLog.setDatFilePath(this.datFilePath);
                frameLogs.add(continuousFrameLog);
                // 清空已记录连续帧
                continuousFrameArr[0] = null;
                continuousFrameArr[1] = null;
            }
        }

        /* 关闭虚拟信道数据输出流 */
        this.virtualChannelOutputStreamMap.forEach((key, stream) -> {
            try {
                stream.flush();
                stream.close();
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        /* 保存帧质量数据 */
        final String[] virtualChannelQualityDetail = {JacksonUtil.toJsonString(this.virtualChannelQualityInfoMap)};
        this.virtualChannelCodeNameMap.forEach((code, name) -> {
            virtualChannelQualityDetail[0] = virtualChannelQualityDetail[0].replace(code, name);
        });
        double datFileQuality = 0.00;
        try{
            datFileQuality = BigDecimal.valueOf((this.frameQualityInfo.getRightCount() * 100.0) / this.frameQualityInfo.getTotalCount()).setScale(4, RoundingMode.HALF_DOWN).doubleValue();
        }catch (Exception e){
            e.printStackTrace();
            log.error("请注意改包没有提取出虚拟信道的数据！！！！！！！！{}");
        }
        ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaUpdate()
                .eq(BDataTransmissionTask::getId, super.dataTransmissionTask.getId())
                .set(BDataTransmissionTask::getDatFileQualityDetail, JacksonUtil.toJsonString(this.frameQualityInfo))
                .set(BDataTransmissionTask::getDatFileQuality, datFileQuality)
                .set(BDataTransmissionTask::getVirtualChannelQualityDetail, virtualChannelQualityDetail[0])
                .update();

        /* 保存各虚拟信道连续性帧日志 */
        // 去掉空帧连续性日志
        frameLogs = frameLogs.stream()
                .filter(e -> !"空帧".equals(e.getVirtualChannelName()))
                .collect(Collectors.toList());
        // 连续性日志入库
        ServiceUtil.serviceUtil.dataTransmissionFrameLogService.saveBatch(frameLogs);
    }

    /**
     * 遥测帧差错控制域校验
     */
    public Boolean validateErrorControlCode(byte[] bytes) {
        if (super.validateConfig == null) {
            return true;
        }
        Integer bitOffset = super.validateConfig.getBitOffset();
        Integer bitLength = super.validateConfig.getBitLength();
        String handleDetailJson = super.validateConfig.getHandleDetail();
        Map<String, String> handleDetail = JacksonUtil.parseObject(handleDetailJson, Map.class);

        // 进行校验的位置
        int calcBitOffset = Integer.parseInt(handleDetail.get("bitOffset"));
        // 进行校验的长度
        int calcBitLength = Integer.parseInt(handleDetail.get("bitLength"));
        // 进行校验的方式
        String calcMethod = handleDetail.get("method");

        switch (calcMethod) {
            case "CRC16CCITTFalse":
                /* 计算差错控制域 */
                int calcByteStart = calcBitOffset >> 3;
                int calcByteEnd = (calcBitOffset + calcBitLength) >> 3;
                byte[] calcData = ByteUtil.getBytes(bytes, calcByteStart, calcByteEnd);
                CRC16CCITTFalse crc16CCITTFalse = new CRC16CCITTFalse();
                crc16CCITTFalse.update(calcData);
                long errorControlCode = crc16CCITTFalse.getValue();
                /* 比较差错控制域 */
                int byteStart = bitOffset >> 3;
                int byteEnd = (bitOffset + bitLength) >> 3;
                byte[] actualErrorControlCode = ByteUtil.getBytes(bytes, byteStart, byteEnd);
                return new BigInteger(1, actualErrorControlCode).longValue() == errorControlCode;
            default:
                throw new RuntimeException("不支持的数传帧校验方式，" + calcMethod);
        }
    }

    /**
     * 校验遥测帧中固定值
     */
    public Boolean checkFixedValue(byte[] bytes) {
        for (BDataTransmissionFrameConfig fixedValueConfig : super.fixedValueConfigs) {
            String beCheckedValue = ByteUtil.getBits(bytes, fixedValueConfig.getBitOffset(), fixedValueConfig.getBitLength());
            if (!fixedValueConfig.getHandleDetail().equals(beCheckedValue)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 虚拟信道数据分组
     */
    public void classifyFrame(String virtualChannel, byte[] bytes) {
        if (!virtualChannelOutputStreamMap.containsKey(virtualChannel)) {
            return;
        }
        BufferedOutputStream outputStream = virtualChannelOutputStreamMap.get(virtualChannel);
        try {
            outputStream.write(bytes);
        } catch (Exception e) {
            this.initOutputEnvironment();
            log.error("数传任务" + super.dataTransmissionTaskId + "分类数据写入失败！", e);
        }
    }

    /**
     * 数传文件提取数传帧
     */
    public void fastExtract(Long satelliteId, String inputPath, String outputPath) throws Exception {
        log.info("文件{}准备进行数传文件预处理...", inputPath);
        TimeInterval timer = DateUtil.timer();

        BDataTransmissionFrameConfig syncCodeConfig = ServiceUtil.serviceUtil.dataTransmissionFrameConfigService.lambdaQuery()
                .select(BDataTransmissionFrameConfig::getHandleDetail)
                .eq(BDataTransmissionFrameConfig::getSatelliteId, satelliteId)
                .eq(BDataTransmissionFrameConfig::getName, "同步头")
                .one();
        BDataTransmissionFrameConfig versionConfig = ServiceUtil.serviceUtil.dataTransmissionFrameConfigService.lambdaQuery()
                .select(BDataTransmissionFrameConfig::getHandleDetail)
                .eq(BDataTransmissionFrameConfig::getSatelliteId, satelliteId)
                .eq(BDataTransmissionFrameConfig::getName, "版本号")
                .one();
        BDataTransmissionFrameConfig satCodeConfig = ServiceUtil.serviceUtil.dataTransmissionFrameConfigService.lambdaQuery()
                .select(BDataTransmissionFrameConfig::getHandleDetail)
                .eq(BDataTransmissionFrameConfig::getSatelliteId, satelliteId)
                .eq(BDataTransmissionFrameConfig::getName, "航天器标识符")
                .one();
        BDataTransmissionFrameConfig frameLengthConfig = ServiceUtil.serviceUtil.dataTransmissionFrameConfigService.lambdaQuery()
                .select(BDataTransmissionFrameConfig::getHandleDetail)
                .eq(BDataTransmissionFrameConfig::getSatelliteId, satelliteId)
                .eq(BDataTransmissionFrameConfig::getHandleType, HandleTypeEnum.FRAME_LENGTH.getType())
                .one();
        byte[] frameHeader = HexUtil.binToBytes(syncCodeConfig.getHandleDetail()
                + versionConfig.getHandleDetail() + satCodeConfig.getHandleDetail().substring(0, 6));
        int frameHeaderLen = frameHeader.length;

        int frameLen = Integer.parseInt(frameLengthConfig.getHandleDetail());
        int frameLenExceptHeader = frameLen - frameHeaderLen;

        File inputFile = new File(inputPath);
        BufferedInputStream inputStream = new BufferedInputStream(new FileInputStream(inputFile));
        BufferedOutputStream outputStream = new BufferedOutputStream(new FileOutputStream(outputPath));

        FastByteBuffer frameBuffer = new FastByteBuffer();

        byte[] dataBuf = new byte[frameLen];
        byte[] restBuf = new byte[]{};
        while (inputStream.read(dataBuf) != -1) {
            int matchedHeaderCount = 0; // 符合头计数
            dataBuf = ArrayUtil.addAll(restBuf, dataBuf);
            int dataBufLen = dataBuf.length;
            restBuf = new byte[]{};
            for (int handleIndex = 0; handleIndex < dataBufLen; handleIndex++) {
                /* 如果还在寻找帧头 */
                if (matchedHeaderCount != frameHeaderLen) {
                    /* 如果剩余的数据不够存放一个头了，直接数据留给下一帧 */
                    if ((dataBufLen - handleIndex) < frameHeaderLen) {
                        restBuf = Arrays.copyOfRange(dataBuf, handleIndex, dataBufLen);
                        // log.info("剩余数据不够存放帧头：{}", HexUtil.bytesToHex(restBuf));
                        break;
                    }

                    /* 帧头匹配 */
                    if (dataBuf[handleIndex] == frameHeader[matchedHeaderCount]) {
                        /* 匹配成功+1，直到匹配完全 */
                        matchedHeaderCount++;
                        if (matchedHeaderCount != frameHeaderLen) {
                            continue;
                        }
                    } else {
                        /* 但凡匹配失败，置0 */
                        matchedHeaderCount = 0;
                        continue;
                    }
                }

                /* 已经找到帧头了，查看剩余长度 */
                int remainingDataLen = dataBufLen - handleIndex;
                if (remainingDataLen >= frameLenExceptHeader) {
                    /* 剩余长度足够存放数据域 */
                    frameBuffer.append(frameHeader).append(Arrays.copyOfRange(dataBuf, handleIndex + 1, handleIndex + 1 + frameLenExceptHeader));
                    handleIndex = handleIndex + frameLenExceptHeader;
                    outputStream.write(frameBuffer.toArray());
                    // log.info("匹配到帧{}", HexUtil.bytesToHex(frameBuffer.toArray()));
                    frameBuffer.reset();
                    matchedHeaderCount = 0;
                    continue;
                } else {
                    /* 剩余长度不够存放数据域，直接把当前数据留给下次读文件 */
                    restBuf = Arrays.copyOfRange(dataBuf, handleIndex - frameHeaderLen + 1, dataBufLen);
                    // log.info("数据{}留给下一帧", HexUtil.bytesToHex(restBuf));
                    break;
                }
            }
        }
        outputStream.flush();
        outputStream.close();
        inputStream.close();

        double costMs = timer.intervalMs();
        double handleSpeed = (inputFile.length() / 1024.0 / 1024) / (costMs / 1000.0);
        log.info("文件{},预处理完成,耗时：{}ms,处理速度{}MB/s,处理20GB文件预计耗时{}s", inputFile, costMs, handleSpeed, 20 * 1024.0 / handleSpeed);
    }

    @Data
    public static class FrameQualityInfo {
        private Long totalCount = 0L;
        private Long rightCount = 0L;
        private Long errorCount = 0L;

        public void increaseTotalCount() {
            ++this.totalCount;
        }

        public void increaseRightCount() {
            ++this.rightCount;
        }

        public void increaseErrorCount() {
            ++this.errorCount;
        }
    }

    @Data
    public static class VirtualChannelQualityInfo {
        private Long totalCount = 0L;
        private Long rightCount = 0L;
        private Long errorCount = 0L;

        public void increaseRightCount() {
            ++this.rightCount;
            ++this.totalCount;
        }

        public void increaseErrorCount(Long errorNum) {
            this.errorCount += errorNum;
            this.totalCount += errorNum;
        }
    }
}
