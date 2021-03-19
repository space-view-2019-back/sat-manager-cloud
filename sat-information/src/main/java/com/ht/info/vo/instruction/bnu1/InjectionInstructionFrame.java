package com.ht.info.vo.instruction.bnu1;

import com.ht.info.utils.CalculateUtil;
import com.ht.info.utils.HexUtil;
import com.ht.info.utils.StrUtil;

import cn.hutool.core.io.checksum.crc16.CRC16CCITTFalse;
import lombok.Data;
import lombok.extern.log4j.Log4j;

/**
 * @program: sat_manager
 * @description: 京师一号注入数据遥控帧格式
 * @author: JiachengLai
 * @create: 2020-08-20
 **/

@Log4j
@Data
public class InjectionInstructionFrame {
    private String bootCode; // 引导码
    private String remoteControlFrame; // 遥控帧，包含地址同步字、方式字、遥控注入数据、CRC（16Bit）
    private String addressCode = "8775"; // 地址同步字
    private String patternCode; // 方式字
    private InjectionInstructionBlock dataField; // 遥控注入数据（加扰前，包含主导头、数据域、差错控制字）
    private String xorDataField; // 遥控注入数据（加扰后）
    private String xorKey = "146F"; // 异或字，需要加扰的内容为遥控注入数据，加扰后数据为xorDataField，原值为rawxorDataField
    private String crc; // CRC校验码，校验"遥控注入数据" 京师使用的CRC计算方式为CRC-16/CCITT-FALSE x16+x12+x5+1 初态为FFFF

    public InjectionInstructionFrame(String dataField) {
        String repeat = StrUtil.repeat("10", 128 >> 1); // 引导头 重复AA
        this.bootCode = HexUtil.bin2Hex(repeat);
        this.dataField = new InjectionInstructionBlock(dataField);
        this.patternCode = this.calcPatternCode();
        this.xorDataField = this.calcXorInsCode();
        this.crc = this.calcCRC();
        this.remoteControlFrame = StrUtil.concat(true, this.addressCode, this.patternCode,
                this.xorDataField, this.crc);
    }

    public String calcPatternCode() {
        int length = this.dataField.toString().length() >> 1;
        String patternCode;
        switch (length) {
            case 16:
                patternCode = "5A";
                break;
            case 64:
                patternCode = "69";
                break;
            case 128:
                patternCode = "59";
                break;
            case 256:
                patternCode = "A5";
                break;
            default:
                log.error("程控数据块长度（" + length + "字节）错误");
                throw new RuntimeException("无对应方式字");
        }
        return patternCode;
    }

    public String calcXorInsCode() {
        return CalculateUtil.doubleByteXorForHexStr(this.dataField.toString(), this.xorKey);
    }

    public String calcCRC() {
        CRC16CCITTFalse crc16CCITTFalse = new CRC16CCITTFalse();
        crc16CCITTFalse.update(HexUtil.hexToBytes(this.xorDataField));
        return StrUtil.padPre(crc16CCITTFalse.getHexValue().toUpperCase(), 4, '0');
    }

    @Override
    public String toString() {
        return StrUtil.concat(true, bootCode, remoteControlFrame);
    }

    public static void main(String[] args) {
        String rawxorDataField = "037540FF0080D2001A0E1FE29F3318AAAA0E1FE2A03405AAAA0E1FE2A13313AAAA0E1FE3750A16AAAA0E1FE3760A40AAAA0E1FE389460166AA0E1FE38A4F0066AA0E1FE38B0F03AAAA0E1FE3914F0166AA0E1FE3920F0DAAAA0E1FE3930F10AAAA0E1FE3940E02AAAA0E1FE3970F00AAAA0E1FE39A0E0CAAAA0E1FE3A80E10AAAA0E1FE5EC0E0DAAAA0E1FE5ED3316AAAA0E1FE5EE0F01AAAA0E1FE5EF4F01AA990E1FE5F03314AAAA0E1FE5F13404AAAA0E1FE5F24F00AA990E1FE5F30A41AAAA0E1FE6E30E11AAAA0E1FE6E54601AA990E1FE6E70A17AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAF869";
        InjectionInstructionFrame dataInjectionInstruction = new InjectionInstructionFrame(rawxorDataField);
        System.out.println(dataInjectionInstruction.toString());
    }
}