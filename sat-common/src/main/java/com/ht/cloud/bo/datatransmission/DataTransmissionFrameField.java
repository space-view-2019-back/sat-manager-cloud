package com.ht.cloud.bo.datatransmission;

import com.ht.cloud.enums.DataTransmissionFieldTypeEnum;
import com.ht.cloud.utils.JacksonUtil;
import lombok.Data;

import java.util.Map;

/**
 * @program: sat-manager-cloud-data-transmission
 * @description: 数传帧字段内容
 * @author: JiachengLai
 * @create: 2022-11-13
 **/

@Data
public class DataTransmissionFrameField {

    /**
     * 字段名称
     */
    private String name;

    /**
     * 位偏移量
     */
    private Integer bitOffset;

    /**
     * 位长度
     */
    private Integer bitLength;

    /**
     * 字段类型
     */
    private DataTransmissionFieldTypeEnum type;

    /**
     * 字段详情
     */
    private String detail;

    /**
     * 字段详情Map
     */
    private Map<String, String> detailMap;

    public void setDetail(String detail) {
        this.detail = detail;

        switch (type) {
            case CHANNEL:
            case ERROR_CONTROL_CODE:
                this.detailMap = JacksonUtil.jsonToMap(this.detail, String.class, String.class);
                break;
        }
    }
}
