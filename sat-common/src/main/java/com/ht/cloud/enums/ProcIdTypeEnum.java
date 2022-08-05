package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

/**
 * 遥测参数解析协议类型枚举类
 */
@AllArgsConstructor
public enum ProcIdTypeEnum {
    UNKNOWN(0, "未知"),
    COMPLEMENT(67, "补码"),
    DOUBLE(68, "双精度"),
    CURVE(69, "曲线"),
    FLOAT(70, "浮点"),
    DESCRIPTION(77, "描述"),
    DIRECT_READ(82, "直读"),
    TEMPERATURE(84, "温度"),
    OTHER_HANDLER(87, "外挂处理"),
    COMPLEMENT_CURVE(88, "补码曲线");

    @Setter
    @EnumValue
    private Integer type;

    @Getter
    @Setter
    private String desc;

    @JsonCreator
    public static ProcIdTypeEnum getEnumByType(Integer type) {
        ProcIdTypeEnum[] enums = ProcIdTypeEnum.values();
        for (ProcIdTypeEnum temp : enums) {
            if (temp.type.equals(type)) {
                return temp;
            }
        }
        return null;
    }

    @JsonValue
    public Integer getType() {
        return type;
    }
}
