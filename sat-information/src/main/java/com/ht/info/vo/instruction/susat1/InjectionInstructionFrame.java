package com.ht.info.vo.instruction.susat1;

import cn.hutool.core.io.checksum.crc16.CRC16CCITTFalse;
import com.ht.info.utils.CalculateUtil;
import com.ht.info.utils.HexUtil;
import com.ht.info.utils.StrUtil;
import lombok.Data;
import lombok.extern.log4j.Log4j;

/**
 * @program: sat_manager
 * @description: 苏丹一号注入数据遥控帧格式
 * @author: JiachengLai
 * @create: 2020-08-20
 **/

@Log4j
@Data
public class InjectionInstructionFrame {
    private String bootCode; // 引导码
    private String remoteControlFrame; // 遥控帧，包含地址同步字、方式字、遥控注入数据、CRC（16Bit）
    private String addressCode = "87A2"; // 地址同步字
    private String patternCode; // 方式字
    private InjectionInstructionBlock dataField; // 遥控注入数据（加扰前，包含主导头、数据域、差错控制字）
    private String xorDataField; // 遥控注入数据（加扰后）
    private String xorKey = "146F"; // 异或字，需要加扰的内容为遥控注入数据，加扰后数据为xorDataField，原值为rawInstructionCode
    private String crc; // CRC校验码，校验"遥控注入数据" 苏丹使用的CRC计算方式为CRC-16/CCITT-FALSE x16+x12+x5+1 初态为FFFF

    public InjectionInstructionFrame(String dataField) {
        String repeat = StrUtil.repeat("10", 128 / 2);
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
        String rawInstructionCode = "03A240FF00809200120F472FC1340DAAAA0F472FC23405AAAA0F47301C0A14AAAA0F473021460166AA0F4730420A12AAAA0F47304C460066AA0F47304E0A16AAAA0F4730520605AAAA0F4730540601AAAA0F4730760E14AAAA0F4731990E16AAAA0F47319B0602AAAA0F47319C4601AA990F47319D4600AA990F47319E0A17AAAA0F47319F0A15AAAA0F4731A00A13AAAA0F4731A1340CAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAACF45";
        InjectionInstructionFrame dataInjectionInstruction = new InjectionInstructionFrame(rawInstructionCode);
        System.out.println(dataInjectionInstruction.toString());
    }
}