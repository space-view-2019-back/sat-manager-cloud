package com.ht.cloud.model.bo;

import com.ht.cloud.model.entity.BTemperature;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = false)
public class IntgTemperature {

    /**
     * 电阻类型，1-上拉电阻 2-下拉电阻
     */
    private Integer resistanceType;

    /**
     * 参数代号
     */
    private String paramCode;

    /**
     * 基准电压
     */
    private String referenceVoltage;

    /**
     * 固定电阻阻值
     */
    private Double fixedResistance;

    /**
     * 热敏电阻计算公式y=kx+b中的k
     */
    private String thermistorValueK;

    /**
     * 热敏电阻计算公式y=kx+b中的b
     */
    private String thermistorValueB;

    /**
     * 固定值a
     */
    private Double valueA;

    /**
     * 固定值b
     */
    private Double valueB;

    /**
     * 固定值c
     */
    private Double valueC;

    public IntgTemperature(Integer resistanceType, String paramCode, String referenceVoltage, Double fixedResistance, String thermistorValueK, String thermistorValueB, Double valueA, Double valueB, Double valueC) {
        this.resistanceType = resistanceType;
        this.paramCode = paramCode;
        this.referenceVoltage = referenceVoltage;
        this.fixedResistance = fixedResistance;
        this.thermistorValueK = thermistorValueK;
        this.thermistorValueB = thermistorValueB;
        this.valueA = valueA;
        this.valueB = valueB;
        this.valueC = valueC;
    }

    public static IntgTemperature transEntity(BTemperature item) {
        return new IntgTemperature(item.getResistanceType(), item.getParamCode(), item.getReferenceVoltage(), item.getFixedResistance(), item.getThermistorValueK(), item.getThermistorValueB(), item.getValueA(), item.getValueB(), item.getValueC());
    }


}
