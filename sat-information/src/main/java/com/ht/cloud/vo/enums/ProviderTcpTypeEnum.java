package com.ht.cloud.vo.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 
 * Description: TCP 的使用类型
 *
 * @author wh
 * @date 2021年05月24日
 */
@Getter
@AllArgsConstructor
public enum ProviderTcpTypeEnum {

    RECEIVE_TELEMETRY(1, "接收遥测帧"), SEND_INSTRUCTION(2, "发送指令");

    private Integer type;
    private String desc;

    public static ProviderTcpTypeEnum getEnum(Integer type) {
        ProviderTcpTypeEnum[] enums = ProviderTcpTypeEnum.values();
        for (ProviderTcpTypeEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        return null;
    }

}
