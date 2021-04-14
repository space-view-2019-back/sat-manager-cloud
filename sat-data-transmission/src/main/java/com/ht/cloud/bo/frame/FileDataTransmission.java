package com.ht.cloud.bo.frame;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.utils.*;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.util.*;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-02
 **/

@Slf4j
@Getter
@Setter
public class FileDataTransmission extends BaseDataTransmission {
    private String filePath; // 数传文件路径
    private File file; // 数传文件
    private String fileName; // 数传文件名称
    private String outputFilePath = "C:\\Users\\JiachengLai\\Desktop\\数传文件\\分组文件\\";

    private Map<String, Long> dataTypeFrameCountMap = new HashMap<>(); // key-dataType value-frameCount
    private Map<String, String> dataTypePlayBackAddrMap = new HashMap<>(); // key-dataType value-playBackAddr

    /**
     * key: 具体的虚拟信道标识符
     * value：BufferedOutputStream对应数传产出数据的输出流
     */
    private Map<String, BufferedOutputStream> dataTypeFileOutputStreamMap;


    public FileDataTransmission(Long satelliteId, String filePath) {
        super(satelliteId);
        this.filePath = filePath;
    }

    @Override
    public void loadFile(String filePath) {
        this.file = new File(filePath);
        this.fileName = this.file.getName();
    }

    @Override
    public void createOutputFolders(String outputFilePath) {
        File outputFolder = new File(outputFilePath);
        if (!outputFolder.exists()) {
            log.info("已创建文件夹{}", outputFolder);
            outputFolder.mkdirs();
        }
    }


    @Override
    public void unpack() {
        /* 加载数传文件解析规则 */
        super.loadDataTransmissionConfig();
        /* 加载数传文件与各数传产出文件输出流 */
        this.loadFileAndStream();
        /* 遍历文件 */
        try {
            this.readFile();
        } catch (Exception e) {
            log.error(this.fileName + "解析异常，", e);
        }
    }

    @Override
    public Boolean checkFixedValue(byte[] bytes) {
        for (BDataTransmissionFrameConfig fixedValueConfig : super.fixedValueConfigs) {
            String beCheckedValue = ByteUtil.getBits(bytes, fixedValueConfig.getBitOffset(), fixedValueConfig.getBitLength());
            if (!fixedValueConfig.getHandleDetail().equals(beCheckedValue)) {
                log.info("{}校验不通过！", fixedValueConfig.getName());
                return false;
            }
        }
        return true;
    }

    @Override
    public void readFile() throws Exception {
        BufferedInputStream bufferedInputStream = new BufferedInputStream(new FileInputStream(this.file));

        /* 每次读取50帧 */
        int frameLen = Integer.parseInt(frameLengthConfig.getHandleDetail());
        byte[] buf = new byte[frameLen * 50];

        TimeInterval timer = DateUtil.timer();
        while (bufferedInputStream.read(buf) != -1) {
            for (int i = 0; i < 50; i++) {
                byte[] handledBytes = Arrays.copyOfRange(buf, i * (frameLen), (i + 1) * (frameLen));
                /* 校验CRC */

                /* 校验固定值 */
                if (!this.checkFixedValue(handledBytes)) {
                    continue;
                }

                /* 获取数据类型 */
                String dataType = ByteUtil.getBits(handledBytes, super.dataTypeConfig.getBitOffset(), super.dataTypeConfig.getBitLength());

                /* 连续性校验 */
                long currentCount = Long.parseLong(ByteUtil.getBits(handledBytes, super.continueConfig.getBitOffset(), super.continueConfig.getBitLength()), 2);
                int maxFrameCount = 2 << (super.continueConfig.getBitLength() - 1) - 1;

                DataTransmissionFrame currentFrame = new DataTransmissionFrame();
                currentFrame.setFrameData(handledBytes);
                currentFrame.setFrameCount(currentCount);
                currentFrame.setFrameType(dataType);

                boolean isContinue = this.isContinuous(currentFrame, maxFrameCount);

                /* 数据分类 */
                this.classifyFrame(dataType, handledBytes);
            }
        }
        log.info("分组耗时:{}ms", timer.interval());
    }

    @Override
    public void classifyFrame(String dataType, byte[] bytes) {
        /* 数据分类 */
        if (!dataTypeFileOutputStreamMap.containsKey(dataType)) {
            return;
        }
        BufferedOutputStream bufferedOutputStream = dataTypeFileOutputStreamMap.get(dataType);
        byte[] dataBytes = Arrays.copyOfRange(bytes, super.dataConfig.getBitOffset() >> 3, (super.dataConfig.getBitOffset() + super.dataConfig.getBitLength()) >> 3);
        try {
            bufferedOutputStream.write(dataBytes);
        } catch (Exception e) {
            log.error("数传数据分类中分类数据写入失败！", e);
        }
    }

    @Override
    public void loadFileAndStream() {
        /* 加载数传文件 */
        this.loadFile(this.filePath);
        /* 创建数传产出数据输出文件夹 */
        this.outputFilePath = this.outputFilePath + this.fileName + "//";
        this.createOutputFolders(this.outputFilePath);
        /* 根据数传产出文件类型生成文件输出流 */
        this.dataTypeFileOutputStreamMap = new HashMap<>();
        Map<String, String> handleDetailMap = JacksonUtil.parseObject(super.dataTypeConfig.getHandleDetail(), HashMap.class);
        handleDetailMap.forEach((dataType, fileName) -> {
            try {
                File file = new File(this.outputFilePath + fileName);
                if (!file.exists()) {
                    file.createNewFile();
                }
                this.dataTypeFileOutputStreamMap.put(dataType, new BufferedOutputStream(new FileOutputStream(file)));
            } catch (Exception e) {
            }
        });

    }

    @Override
    public void calcCheckSum() {

    }

    @Override
    public boolean isContinuous(DataTransmissionFrame currentFrame, long maxFrameCount) {
        /* 获取帧类型 */
        String frameType = currentFrame.getFrameType();
        Long currentFrameCount = currentFrame.getFrameCount();
        /* 若缓存中暂无连续性标识，记录并返回 */
        Long frameCount = this.dataTypeFrameCountMap.get(frameType);
        if (frameCount == null) {
            this.dataTypeFrameCountMap.put(frameType, currentFrameCount);
            return true;
        }
        long preFrameCountNum = Long.parseLong(frameCount.toString());
        /* 若连续，记录当前帧计数并返回 */
        if (CalculateUtil.circleAdd(preFrameCountNum, 1, maxFrameCount) == currentFrameCount) {
            this.dataTypeFrameCountMap.put(frameType, currentFrameCount);
            return true;
        }
        /* 若不连续,报警返回 */
        log.info("{}文件，第{}->{}帧不存在,不包含这两帧！", this.fileName, preFrameCountNum, currentFrameCount);
        this.dataTypeFrameCountMap.put(frameType, currentFrameCount);
        return false;
    }
}
