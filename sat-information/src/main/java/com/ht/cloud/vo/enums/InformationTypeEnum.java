package com.ht.cloud.vo.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 
 * Description: 数据类型标识
 *
 * @author wh
 * @date 2021年05月24日
 */
@Getter
@AllArgsConstructor
public enum InformationTypeEnum {

    TELEMETRY("00100603", "卫星遥测"), TELEMETRY_PLAYBACK("00100604", "卫星遥测(回放)"), INSTRUCTION("00100605", "卫星遥控"),
    HEARTBEAT("00060001", "链路监视"), ACK("00050101", "应答");

    private String hexCode;
    private String desc;

    public static InformationTypeEnum getEnum(String hexCode) {
        for (InformationTypeEnum enums : InformationTypeEnum.values()) {
            if (enums.getHexCode().equals(hexCode)) {
                return enums;
            }
        }
        return null;
    }
}
