package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

/**
 * 遥测类型
 */
@AllArgsConstructor
public enum TelemetryTypeEnum {
    REALTIME((byte) 1, "测控实时"),
    DELAYED((byte) 2, "测控延时"),
    CAN_REALTIME((byte) 3, "CAN实时"),
    CAN_DELAYED((byte) 4, "CAN延时"),
    MIXED((byte) 5, "混合"),
    CAN_MIXED((byte) 6, "CAN混合");

    @Setter
    @EnumValue
    private byte type;

    @Getter
    @Setter
    private String desc;

    @JsonCreator
    public static TelemetryTypeEnum getEnumByType(byte type) {
        TelemetryTypeEnum[] enums = TelemetryTypeEnum.values();
        for (TelemetryTypeEnum temp : enums) {
            if (temp.type == type) {
                return temp;
            }
        }
        return null;
    }

    @JsonValue
    public byte getType() {
        return type;
    }

    public static TelemetryTypeEnum getPackageType(Boolean delayFlag, Boolean canFlag) {
        if (delayFlag) {
            if (canFlag) {
                return CAN_DELAYED;
            } else {
                return DELAYED;
            }
        } else {
            if (canFlag) {
                return CAN_REALTIME;
            } else {
                return REALTIME;
            }
        }
    }

    public static TelemetryTypeEnum getPackageType(DelayFlagEnum delayFlagEnum, Boolean canFlag) {
        switch (delayFlagEnum) {
            case REALTIME:
                if (canFlag) {
                    return CAN_REALTIME;
                } else {
                    return REALTIME;
                }
            case DELAYED:
                if (canFlag) {
                    return CAN_DELAYED;
                } else {
                    return DELAYED;
                }
        }
        return null;
    }
}
