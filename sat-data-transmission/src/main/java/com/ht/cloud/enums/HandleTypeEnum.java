package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-09
 **/

@Getter
@AllArgsConstructor
public enum HandleTypeEnum {
    FRAME_LENGTH(0, "遥测帧长度"),
    FIXED_VALUE(1, "固定值"),
    DATA_TYPE(2, "虚拟信道标识符"),
    CONTINUE_FLAG(3, "连续性标识"),
    PLAYBACK_ADDRESS(4, "回放地址"),
    DATA(5, "数据域"),
    CHECK_SUM(6, "校验域");

    private Integer type; // handleType
    private String desc; // 描述值
}
