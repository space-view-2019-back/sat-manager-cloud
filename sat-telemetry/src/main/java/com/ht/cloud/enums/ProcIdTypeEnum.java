package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ProcIdTypeEnum {
    COMPLEMENT(67),        // 补码
    DOUBLE(68),            // 双精度
    CURVE(69),             // 曲线
    FLOAT(70),             // 浮点
    DESCRIPTION(77),       // 描述
    DIRECT_READ(82),       // 直读
    TEMPERATURE(84),       // 温度
    OTHER_HANDLER(87),     // 外挂处理
    COMPLEMENT_CURVE(88);  // 补码曲线

    private Integer type;

    public static ProcIdTypeEnum getEnumByType(Integer type) {
        ProcIdTypeEnum[] enums = ProcIdTypeEnum.values();
        for (ProcIdTypeEnum temp : enums) {
            if (temp.type.equals(type)) {
                return temp;
            }
        }
        throw new RuntimeException("不存在该枚举项");
    }
}
