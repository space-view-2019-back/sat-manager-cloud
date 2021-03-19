package com.ht.info.vo.instruction.susat1;

import com.ht.info.utils.HexUtil;
import com.ht.info.utils.StrUtil;
import lombok.Data;

/**
 * @program: sat_manager
 * @description: 苏丹一号直接指令
 * @author: JiachengLai
 * @create: 2020-08-19
 **/

@Data
public class DirectInstruction {
    private String bootCode; // 引导码
    private String remoteControlFrame; // 遥控帧，包含地址同步字、方式字、遥控注入数据
    private String addressCode; // 地址同步字
    private String patternCode; // 方式字
    private String instructionCode; // 指令码

    public DirectInstruction(String instructionCode) {
        this.bootCode = HexUtil.bin2Hex(StrUtil.repeat("10", 128 >> 1));
        this.addressCode = "87A2";
        this.patternCode = "CC";
        this.instructionCode = instructionCode;
        this.remoteControlFrame = StrUtil.concat(true, this.bootCode, this.remoteControlFrame);
    }
}
