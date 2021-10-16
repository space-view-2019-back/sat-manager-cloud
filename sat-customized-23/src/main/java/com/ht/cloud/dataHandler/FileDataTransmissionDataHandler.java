package com.ht.cloud.dataHandler;

import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.io.checksum.crc16.CRC16CCITTFalse;
import com.ht.cloud.entity.BDataTransmissionErrorFrameLog;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.entity.BDataTransmissionTask;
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
import java.util.*;

/**
 * @program: sat-manager-cloud
 * @description: 文件类型数传数据解析基类
 * @author: JiachengLai
 * @create: 2021-07-19
 **/

@Slf4j
@Getter
@Setter
public class FileDataTransmissionDataHandler extends BaseDataTransmissionDataHandler {
    /**
     * 数传源文件路径
     */
    private String sourceFilePath;

    /**
     * 数传源文件对象
     */
    private File sourceFile;

    /**
     * 数传源文件名
     */
    private String sourceFileName;

    /**
     * 数传文件输出路径
     */
    private String outputFileFolderPath;

    /**
     * key: 具体的虚拟信道标识符
     * value：BufferedOutputStream对应数传产出数据的输出流
     */
    private Map<String, BufferedOutputStream> virtualChannelOutputStreamMap;

    /**
     * 各虚拟信道上一帧的值
     */
    private Map<String, DataTransmissionFrame> virtualChannelFrameMap;

    /**
     * 数传数据帧质量信息（仅校验CRC和固定位）
     */
    private FrameQualityInfo frameQualityInfo = new FrameQualityInfo();

    /**
     * 各虚拟信道帧质量信息（校验帧连续性）
     */
    private Map<String, VirtualChannelQualityInfo> virtualChannelQualityInfoMap;

    public FileDataTransmissionDataHandler(Long satelliteId, Long taskId, String sourceFilePath, String outputFileFolderPath) {
        super(satelliteId, taskId);
        this.sourceFilePath = sourceFilePath;
        this.outputFileFolderPath = outputFileFolderPath;
    }

    /**
     * 开始处理数传文件
     */
    public void startHandle() {
        this.loadDataTransmissionFile();
        this.initOutputEnvironment();
        this.initVirtualChannelFrameMap();
        this.initVirtualChannelQualityInfoMap();
        try {
            this.handleFile();
        } catch (Exception e) {
            log.error("数传文件" + this.sourceFileName + "处理异常！", e);
        }
    }

    /**
     * 数传文件加载
     */
    private void loadDataTransmissionFile() {
        this.sourceFile = new File(this.sourceFilePath);
        this.sourceFileName = this.sourceFile.getName();
    }

    /**
     * 初始化数传文件输出环境（包含输出目录创建、各虚拟信道数据的输出流）
     */
    public void initOutputEnvironment() {
        /* 创建数传产物数据输出文件夹 */
        File outputFolder = new File(this.outputFileFolderPath);
        if (!outputFolder.exists()) {
            log.info("检测到数传文件{}的数传数据输出文件夹不存在，已创建数传数据输出文件夹{}", this.sourceFileName, this.outputFileFolderPath);
            outputFolder.mkdirs();
        }

        /* 为数传各虚拟信道产物数据各自分配文件输出流 */
        this.virtualChannelOutputStreamMap = new HashMap<>();
        Map<String, String> handleDetailMap = JacksonUtil.parseObject(super.virtualChannelConfig.getHandleDetail(), HashMap.class);
        handleDetailMap.forEach((virtualChannel, fileName) -> {
            try {
                File outputFile = new File(this.outputFileFolderPath + fileName);
                if (!outputFile.exists()) {
                    outputFile.createNewFile();
                }
                this.virtualChannelOutputStreamMap.put(virtualChannel, new BufferedOutputStream(new FileOutputStream(outputFile)));
            } catch (Exception e) {
                log.error("数传文件{}创建最终产物文件失败！", e);
            }
        });
    }

    public void initVirtualChannelFrameMap() {
        this.virtualChannelFrameMap = new HashMap<>();
        Map<String, String> handleDetailMap = JacksonUtil.parseObject(super.virtualChannelConfig.getHandleDetail(), HashMap.class);
        handleDetailMap.forEach((virtualChannel, fileName) -> {
            this.virtualChannelFrameMap.put(virtualChannel, null);
        });
    }

    public void initVirtualChannelQualityInfoMap() {
        this.virtualChannelQualityInfoMap = new HashMap<>();
        Map<String, String> handleDetailMap = JacksonUtil.parseObject(super.virtualChannelConfig.getHandleDetail(), HashMap.class);
        handleDetailMap.forEach((virtualChannel, fileName) -> {
            this.virtualChannelQualityInfoMap.put(virtualChannel, new VirtualChannelQualityInfo());
        });
    }

    /**
     * 开始数传文件处理
     */
    public void handleFile() throws Exception {
        TimeInterval timer = DateUtil.timer();
        /* 获取帧长 */
        Integer frameLen = Integer.parseInt(super.frameLengthConfig.getHandleDetail());

        /* 读取文件 */
        BufferedInputStream bufferedInputStream = new BufferedInputStream(new FileInputStream(this.sourceFile));
        byte[] buf = new byte[frameLen];
        int frameCount = -1;
        List<BDataTransmissionErrorFrameLog> errorFrameLogs = new ArrayList<>();
        int maxFrameCount = 2 << (super.virtualChannelFrameCountConfig.getBitLength() - 1) - 1;
        int dataByteStart = super.effectiveDataConfig.getBitOffset() >> 3;
        int dataByteLen = super.effectiveDataConfig.getBitLength() >> 3;
        int dataByteEnd = dataByteStart + dataByteLen;
        long logCount = 0;
        while (true) {
            ++frameCount;
            frameQualityInfo.increaseTotalCount();
            if (bufferedInputStream.read(buf) == -1) {
                break;
            }

            /* 校验固定位 */
            Boolean isValid = this.checkFixedValue(buf);
            if (!isValid) {
                log.info("数传文件{},第{}帧固定值校验失败！", this.sourceFileName, frameCount);
                frameQualityInfo.increaseErrorCount();
                continue;
            }

            /* 校验CRC */
            isValid = this.validateErrorControlCode(buf);
            if (!isValid) {
                log.info("数传文件{},第{}帧差错控制域校验失败！", this.sourceFileName, frameCount);
                frameQualityInfo.increaseErrorCount();
                continue;
            }

            frameQualityInfo.increaseRightCount();
            /* 获取虚拟信道标识与当前虚拟信道帧计数 */
            String virtualChannel = ByteUtil.getBits(buf, super.virtualChannelConfig.getBitOffset(), super.virtualChannelConfig.getBitLength());
            Integer frameCountConfigBitLength = super.virtualChannelFrameCountConfig.getBitLength();
            long frameCountMaxValue = (long) (Math.pow(2, frameCountConfigBitLength) - 1);
            long virtualChannelFrameCount = Long.parseLong(ByteUtil.getBits(buf, super.virtualChannelFrameCountConfig.getBitOffset(), frameCountConfigBitLength), 2);
            int playbackSign = Integer.parseInt(ByteUtil.getBits(buf, super.playbackFlagConfig.getBitOffset(), super.playbackFlagConfig.getBitLength()), 2);
            Integer playbackAddressBitOffset = super.playbackAddressConfig.getBitOffset();
            Integer playbackAddressBitLength = super.playbackAddressConfig.getBitLength();
            String playbackAddress = HexUtil.bytesToHex(ByteUtil.getBytes(buf, playbackAddressBitOffset >> 3, (playbackAddressBitOffset + playbackAddressBitLength) >> 3));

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
            if (preFrame == null) {
                this.virtualChannelQualityInfoMap.get(virtualChannel).increaseRightCount();
            } else {
                Long preFrameCount = preFrame.getFrameCount();
                Long currentFrameCount = currentFrame.getFrameCount();
                if (currentFrameCount != CalculateUtil.circleAdd(preFrameCount, 1, maxFrameCount)) {
                    /* 突然归0，可能是做过数据擦除忽略由此导致的帧不连续问题 */
                    if (currentFrameCount == 0) {

                    } else {
                        /* 虚拟信道帧计数不连续 */
                        BDataTransmissionErrorFrameLog frameLog = new BDataTransmissionErrorFrameLog();
                        frameLog.setVirtualChannelCode(virtualChannel);
                        frameLog.setPreFrameCount(preFrameCount);
                        frameLog.setNextFrameCount(currentFrameCount);
                        frameLog.setPreFrameAddress(preFrame.getPlayBackAddress());
                        frameLog.setNextFrameAddress(playbackAddress);
                        frameLog.setInsertTime(LocalDateTime.now());
                        frameLog.setRetransmitFlag(false);
                        frameLog.setSort(++logCount);
                        frameLog.setDataTransmissionTaskId(super.dataTransmissionTaskId);
                        // 计算前后两问题帧之间的序号差
                        long dValue;
                        if (currentFrameCount > preFrameCount) {
                            dValue = currentFrameCount - preFrameCount - 1;
                        } else {
                            dValue = currentFrameCount + frameCountMaxValue - preFrameCount - 1;
                        }
                        frameLog.setFrameCountDifferentValue(dValue);
                        this.virtualChannelQualityInfoMap.get(virtualChannel).increaseErrorCount(dValue);
                        errorFrameLogs.add(frameLog);
                        log.info("虚拟信道{},帧计数 {}->{} ，不连续...", virtualChannel, preFrameCount, currentFrameCount);
                    }
                } else {
                    // log.info("虚拟信道{},帧计数 {}->{} ，连续...", virtualChannel, preFrameCount, currentFrameCount);
                    this.virtualChannelQualityInfoMap.get(virtualChannel).increaseRightCount();
                }
            }
            this.virtualChannelFrameMap.put(virtualChannel, currentFrame);

            /* 数据分组 */
            byte[] dataByte = Arrays.copyOfRange(buf, dataByteStart, dataByteEnd);
            this.classifyFrame(virtualChannel, dataByte);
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

        /* 关闭文件读取流 */
        bufferedInputStream.close();

        /* 保存帧质量数据 */
        double datFileQuality = BigDecimal.valueOf((this.frameQualityInfo.getRightCount() * 100.0) / this.frameQualityInfo.getTotalCount()).setScale(4, RoundingMode.HALF_DOWN).doubleValue();
        ServiceUtil.serviceUtil.dataTransmissionTaskService.lambdaUpdate()
                .eq(BDataTransmissionTask::getId, super.dataTransmissionTask.getId())
                .set(BDataTransmissionTask::getDatFileQualityDetail, JacksonUtil.toJsonString(this.frameQualityInfo))
                .set(BDataTransmissionTask::getDatFileQuality, datFileQuality)
                .set(BDataTransmissionTask::getVirtualChannelQualityDetail, JacksonUtil.toJsonString(this.virtualChannelQualityInfoMap))
                .update();
        /* 保存各虚拟信道不连续帧日志 */
        ServiceUtil.serviceUtil.dataTransmissionErrorFrameLogService.saveBatch(errorFrameLogs);
        System.out.println("数传数据处理完毕： " + timer.intervalMs());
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
            log.error("数传文件" + this.sourceFileName + "分类数据写入失败！", e);
        }
    }

    @Data
    public class FrameQualityInfo {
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
    public class VirtualChannelQualityInfo {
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
