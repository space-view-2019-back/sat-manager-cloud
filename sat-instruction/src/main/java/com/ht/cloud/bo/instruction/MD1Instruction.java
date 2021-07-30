package com.ht.cloud.bo.instruction;

import cn.hutool.core.io.checksum.crc16.CRC16CCITTFalse;
import com.ht.cloud.utils.CalculateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.StrUtil;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: MD-1指令生成
 * @author: JiachengLai
 * @create: 2021-07-30
 **/

public class MD1Instruction extends BaseInstruction {

    private final String addressCode = "B571"; // 地址同步字
    private final String satCode = "371"; // 航天器标识字
    private final String xorKey = "146F"; // 异或字
    private final Map<Integer, String> methodCodeMap = new HashMap<Integer, String>() {{
        put(16, "5A");
        put(64, "69");
        put(128, "59");
        put(256, "A5");
    }};

    /**
     * 生成直接指令
     *
     * @param directIns 直接指令码
     */
    @Override
    public String generateDirectInstructionFrame(String directIns) {
        String bootCode = HexUtil.bin2Hex(StrUtil.repeat("10", 128 >> 1)); // 引导码
        String addressCode = this.addressCode; // 地址同步字
        String methodCode = "CC"; // 方式字
        return StrUtil.concat(true, bootCode, addressCode, methodCode, directIns);
    }

    /**
     * 生成间接指令（遥控注入数据）
     *
     * @param indirectIns 间接指令码
     */
    @Override
    public String generateIndirectInstructionBlock(String indirectIns) {
        String indirectInsBlock = StrUtil.concat(true, "20", "06", "00", "01", indirectIns, "AA");
        String headerBin = StrUtil.concat(true, "00", "0", "0", "00",
                HexUtil.toFixedLengthBinString(Integer.parseInt(this.satCode, 16), 10)
                , "010000", this.getFrameLengthBin(indirectInsBlock), "00000000"); // 间接指令主导头
        String header = HexUtil.bin2Hex(headerBin);
        String errorControlCode = CalculateUtil.getXorSumForHex(header + indirectInsBlock); // 计算差错控制域
        return header + indirectInsBlock + errorControlCode;
    }

    /**
     * 生成间接指令（注入数据遥控帧格式）
     *
     * @param indirectIns 间接指令码
     */
    @Override
    public String generateIndirectInstructionFrame(String indirectIns) {
        return this.generateRemoteControlFrame(this.generateIndirectInstructionBlock(indirectIns));
    }

    /**
     * 生成注入数据遥控帧
     *
     * @param data 遥测注入数据
     */
    @Override
    public String generateRemoteControlFrame(String data) {
        String bootCode = HexUtil.bin2Hex(StrUtil.repeat("10", 128 >> 1)); // 引导码
        String addressCode = this.addressCode; // 地址同步字
        String methodCode = this.calcMethodCode(data); // 计算方式字
        /* 内容加扰 */
        String encryptedData = CalculateUtil.doubleByteXorForHex(data, this.xorKey); // 加扰后注入数据
        /* 计算CRC */
        CRC16CCITTFalse crc16CCITTFalse = new CRC16CCITTFalse();
        crc16CCITTFalse.update(HexUtil.hexToBytes(encryptedData));
        String crc = StrUtil.padPre(crc16CCITTFalse.getHexValue().toUpperCase(), 4, '0');
        return StrUtil.concat(true, bootCode, addressCode, methodCode, encryptedData, crc);
    }

    @Override
    public String generateInstructionBlock(Long templateId, LocalDateTime startTime, LocalDateTime endTime, Map<Long, String> idSelectedOptionMap) {
        return null;
    }

    @Override
    public String generateInstructionBlock(List<InstructionBlockContent> instructionBlockContents) {
        return null;
    }

    @Override
    public String generateDataBlock(Long categoryId, LocalDateTime startTime, LocalDateTime endTime, Map<Long, String> idSelectedOptionMap) {
        return null;
    }

    @Override
    public String generateDataBlock(Map<Long, List<DataBlockContent>> typeIdContentMap) {
        return null;
    }

    /**
     * 计算方式字
     *
     * @param content 注入数据
     */
    private String calcMethodCode(String content) {
        int length = content.length();
        int byteLen = length >> 1;
        if (byteLen % 16 != 0) {
            throw new RuntimeException("计算方式字的指令长度不为16的倍数");
        }

        String methodCode = this.methodCodeMap.get(byteLen);
        if (StrUtil.isEmpty(methodCode)) {
            throw new RuntimeException("计算方式字的指令长度不合规");
        } else {
            return methodCode;
        }
    }

    /**
     * 获取主导头中的帧长（10bit）
     *
     * @param data 遥测注入数据中的数据域（9、57、121、249字节）
     * @return 二进制帧长
     */
    public String getFrameLengthBin(String data) {
        int dataByteLen = data.length() >> 1;
        if (!Arrays.asList(9, 57, 121, 249).contains(dataByteLen)) {
            throw new RuntimeException("遥测注入数据中的数据域长度不为9|57|121|249字节");
        }
        int injectionDataByteLen = 5 + dataByteLen + 2; // 主导头5字节，差错控制域2字节
        return StrUtil.padPre(Integer.toBinaryString(injectionDataByteLen - 1), 10, '0');
    }
}