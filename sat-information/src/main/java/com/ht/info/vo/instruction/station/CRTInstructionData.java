package com.ht.info.vo.instruction.station;

import com.ht.info.utils.HexUtil;
import com.ht.info.utils.StrUtil;
import com.ht.info.vo.instruction.susat1.InjectionInstructionFrame;
import com.ht.info.vo.instruction.susat1.DirectInstruction;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat_manager
 * @description: 驭星用遥测帧加扰方式
 * @author: JiachengLai
 * @create: 2020-08-19
 **/

@Data
public class CRTInstructionData {
    /**
     * 测控帧数据格式
     * 每个偏移量占4个字节
     */
    private String head = "499602D2";        // 0:        信息头：固定值0x49 96 02 D2 为 1234567890
    private String length;                   // 1:        信息长度=4*N，N为整个测控帧数据长度
    private String padCode = "00000000";     // 2:        填充字,为固定值 0x00 00 00 00
    private String requestCode = "00000001"; // 3:        请求码,为固定值 0x00 00 00 01,1-透明转发（即立即发送）
    private String channel = "00000000";     // 4:        测控通道选择，为固定值0x00 00 00 00, 0:通道0、1：通道1....
    private String instructionLength;        // 5：       遥控消息长度（bit为单位），最大支持24736bit，仅包含"6~N-1"的遥控数据区域
    private String instruction;              // 6~N-3：   遥控数据
    private String checkSum;                 // N-2：     累加检查（校验和）
    private String tail = "B669FD2E";        // N-1：     信息尾：固定值0xB6 69 FD 2E 为 -1234567890

    /**
     * 直接指令包装为CRT指令格式
     */
    public CRTInstructionData(DirectInstruction directInstruction) {
        /* 拼接测控数据 */
        String bootCode = directInstruction.getBootCode();
        String addressCode = directInstruction.getAddressCode();
        String patternCode = directInstruction.getPatternCode();
        String instructionCode = directInstruction.getInstructionCode();
        String trebleInstructionCode = StrUtil.repeat(instructionCode, 3);
        String instruction = StrUtil.concat(true, bootCode, addressCode, patternCode, trebleInstructionCode);
        int ceil = (int) Math.ceil(instruction.length() / 8.0);
        String paddedTrebleInstruction = StrUtil.padAfter(instruction, ceil << 3, "0");
        this.instruction = paddedTrebleInstruction;

        /* 获取遥控消息长度 */
        this.instructionLength = HexUtil.toFixedLengthHexString((long) (paddedTrebleInstruction.length() << 2), 8);

        /* 获取crt消息长度 */
        this.checkSum = "00000000"; // 先随便给个校验和 用于先求length
        this.length = "00000000"; // 先随便给个长度 否则求出来的长度不包含length长度
        this.length = HexUtil.toFixedLengthHexString((long) (this.toString().length() >> 1), 8);

        /* 计算checkSum */
        this.checkSum = this.calcCheckSum(this);
    }

    /**
     * 苏丹注入数据遥控帧包装为CRT指令格式（包含间接指令，程控数据块，程控指令块）
     */
    public CRTInstructionData(InjectionInstructionFrame injectionInstructionFrame) {
        /* 拼接测控数据 */
        String instruction = injectionInstructionFrame.toString();
        int ceil = (int) Math.ceil(instruction.length() / 8.0);
        String paddedTrebleInstruction = StrUtil.padAfter(instruction, ceil << 3, "0");
        this.instruction = paddedTrebleInstruction;

        /* 获取遥控消息长度 */
        this.instructionLength = HexUtil.toFixedLengthHexString((long) (paddedTrebleInstruction.length() << 2), 8);

        /* 获取crt消息长度 */
        this.checkSum = "00000000"; // 先随便给个校验和 用于先求length
        this.length = "00000000"; // 先随便给个长度 否则求出来的长度不包含length长度
        this.length = HexUtil.toFixedLengthHexString((long) (this.toString().length() >> 1), 8);

        /* 计算checkSum */
        this.checkSum = this.calcCheckSum(this);
    }

    /**
     * 京师注入数据遥控帧包装为CRT指令格式（包含间接指令，程控数据块，程控指令块）
     */
    public CRTInstructionData(com.ht.info.vo.instruction.bnu1.InjectionInstructionFrame injectionInstructionFrame) {
        /* 拼接测控数据 */
        String instruction = injectionInstructionFrame.toString();
        int ceil = (int) Math.ceil(instruction.length() / 8.0);
        String paddedTrebleInstruction = StrUtil.padAfter(instruction, ceil << 3, "0");
        this.instruction = paddedTrebleInstruction;

        /* 获取遥控消息长度 */
        this.instructionLength = HexUtil.toFixedLengthHexString((long) (paddedTrebleInstruction.length() << 2), 8);

        /* 获取crt消息长度 */
        this.checkSum = "00000000"; // 先随便给个校验和 用于先求length
        this.length = "00000000"; // 先随便给个长度 否则求出来的长度不包含length长度
        this.length = HexUtil.toFixedLengthHexString((long) (this.toString().length() >> 1), 8);

        /* 计算checkSum */
        this.checkSum = this.calcCheckSum(this);
    }

    /**
     * 计算crt格式测控帧校验和
     */
    public String calcCheckSum(CRTInstructionData crtInstructionData) {
        List<String> line1 = new ArrayList<>();
        List<String> line2 = new ArrayList<>();
        List<String> line3 = new ArrayList<>();
        List<String> line4 = new ArrayList<>();
        String[] result = {"0", "0", "0", "0"};

        /* 将除了checkSum的crt信息每个偏移量（4字节）分为4列（一列一字节） */
        crtInstructionData.setCheckSum("");// 去除累加和
        String crtInstructionDataStr = crtInstructionData.toString();
        for (int i = 0, len = crtInstructionDataStr.length(); i < len; i += 2) {
            String substring = crtInstructionDataStr.substring(i, i + 2);
            switch (i % 8) {
                case 0:
                    line1.add(substring);
                    break;
                case 2:
                    line2.add(substring);
                    break;
                case 4:
                    line3.add(substring);
                    break;
                case 6:
                    line4.add(substring);
                    break;
                default:
            }
        }
        for (int i = 0, size = line1.size(); i < size; i++) {
            result[0] = HexUtil.addHex(result[0], line1.get(i));
            result[1] = HexUtil.addHex(result[1], line2.get(i));
            result[2] = HexUtil.addHex(result[2], line3.get(i));
            result[3] = HexUtil.addHex(result[3], line4.get(i));
        }

        /* 按照16进制进位 */
        int length3 = result[3].length();
        if (length3 > 2) {
            String temp = result[3].substring(0, length3 - 2);
            result[3] = result[3].substring(length3 - 2);
            result[2] = Integer.toHexString(Integer.parseInt(result[2], 16) + Integer.parseInt(temp, 16));
        }
        int length2 = result[2].length();
        if (length2 > 2) {
            String temp = result[2].substring(0, length2 - 2);
            result[2] = result[2].substring(length2 - 2);
            result[1] = Integer.toHexString(Integer.parseInt(result[1], 16) + Integer.parseInt(temp, 16));
        }
        int length1 = result[1].length();
        if (length1 > 2) {
            String temp = result[1].substring(0, length1 - 2);
            result[1] = result[1].substring(length2 - 2);
            result[0] = Integer.toHexString(Integer.parseInt(result[0], 16) + Integer.parseInt(temp, 16));
        }
        int length0 = result[0].length();
        if (length0 > 2) {
            result[0] = result[0].substring(length3 - 2);
        }

        /* 拼接处理后的累加结果 */
        String checkSum = StrUtil.concat(false, result);
        /* 按位取反后加1 */
        String checkSumBin = HexUtil.toFixedLengthBinString(Long.parseLong(checkSum, 16), checkSum.length() << 2);
        String reversedBin = HexUtil.reverseBit(checkSumBin);
        long longCheckSum = Long.parseLong(reversedBin, 2) + 1;// 按位取反后加1
        /* 转16进制并返回 */
        return HexUtil.toFixedLengthHexString(longCheckSum, 8);
    }

    @Override
    public String toString() {
        return StrUtil.concat(true, head, length, padCode, requestCode
                , channel, instructionLength, instruction, checkSum, tail);
    }

    public static void main(String[] args) {
        /* 测试苏丹直接指令 */
        DirectInstruction directInstruction = new DirectInstruction("0813AAAA");
        CRTInstructionData crtInstructionData1 = new CRTInstructionData(directInstruction);
        // System.out.println(crtInstructionData1.toString());
        /* 测试苏丹程控数据块 */
        String dataInject1 = "03A240FF006008008ECCF040ECDE40000000003EAF7E6D3CC81E193EBA79E34CBF410BBFC63D1CC100E6B0404280000000000040ECDE60000000003EAF55E1D90066473EBA5DF8796601EEBFC6339C0EBEDFA4404280000000000040ECDE80000000003EAF34CF9BAE4EB73EBA43C5740A604EBFC62C12AD81ADEB404280000000000040ECDEA0000000003EAF19D6ACD3BFD23EBA29247B2F574EBFC624DD2F1A9FBE404280000000000040ECDEC0000000003EAF027954F42ED73EBA0DA79B557F90BFC61CFFEB074A77404280000000000040ECDEE0000000003EAEE8F63B9799013EB9F52C63F77B6BBFC6137F38C5436C4042800000000000AAAAAADF0C";
        InjectionInstructionFrame suSat1DataInjectionInstruction1Frame = new InjectionInstructionFrame(dataInject1);
        CRTInstructionData crtInstructionData2 = new CRTInstructionData(suSat1DataInjectionInstruction1Frame);
        System.out.println(crtInstructionData2.toString());
        /* 测试京师程控数据块 */
        String dataInject2 = "037540FF0080D2001A0E1FE29F3318AAAA0E1FE2A03405AAAA0E1FE2A13313AAAA0E1FE3750A16AAAA0E1FE3760A40AAAA0E1FE389460166AA0E1FE38A4F0066AA0E1FE38B0F03AAAA0E1FE3914F0166AA0E1FE3920F0DAAAA0E1FE3930F10AAAA0E1FE3940E02AAAA0E1FE3970F00AAAA0E1FE39A0E0CAAAA0E1FE3A80E10AAAA0E1FE5EC0E0DAAAA0E1FE5ED3316AAAA0E1FE5EE0F01AAAA0E1FE5EF4F01AA990E1FE5F03314AAAA0E1FE5F13404AAAA0E1FE5F24F00AA990E1FE5F30A41AAAA0E1FE6E30E11AAAA0E1FE6E54601AA990E1FE6E70A17AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAF869";
        com.ht.info.vo.instruction.bnu1.InjectionInstructionFrame injectionInstructionFrame = new com.ht.info.vo.instruction.bnu1.InjectionInstructionFrame(dataInject2);
        CRTInstructionData crtInstructionData3 = new CRTInstructionData(injectionInstructionFrame);
        System.out.println(crtInstructionData3.toString());
    }
}