package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * 遥测类型
 */
@AllArgsConstructor
public enum TelemetryTypeEnum {
    REALTIME((byte) 1, "实时数据"),
    DELAYED((byte) 2, "延时数据"),
    CAN_REALTIME((byte) 3, "CAN实时数据"),
    CAN_DELAYED((byte) 4, "CAN延时数据"),
    MIXED((byte) 5, "混合数据"),
    CAN_MIXED((byte) 6, "CAN混合数据");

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

    public static TelemetryTypeEnum[] getPackageQueryType(DelayFlagEnum delayFlagEnum, Boolean includeCanData) {
        List<TelemetryTypeEnum> types = new ArrayList<>();
        switch (delayFlagEnum) {
            case ALL:
                types.add(REALTIME);
                types.add(DELAYED);
                if (includeCanData) {
                    types.add(CAN_REALTIME);
                    types.add(CAN_DELAYED);
                }
                break;
            case REALTIME:
                types.add(REALTIME);
                if (includeCanData) {
                    types.add(CAN_REALTIME);
                }
                break;
            case DELAYED:
                types.add(DELAYED);
                if (includeCanData) {
                    types.add(CAN_DELAYED);
                }
                break;
        }
        return types.toArray(new TelemetryTypeEnum[]{});
    }
}
