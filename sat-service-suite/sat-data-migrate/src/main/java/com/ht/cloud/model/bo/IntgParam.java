package com.ht.cloud.model.bo;

import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.enums.ProcIdTypeEnum;
import lombok.Data;


@Data
public class IntgParam {

    /**
     * 主键-int8雪花算法
     */
    private String id;

    /**
     * 参数代号
     */
    private String paraCode;

    /**
     * 系统代号
     */
    private String sysCode;

    /**
     * 参数名
     */
    private String paraName;

    /**
     * 字节长度
     */
    private Integer paraLen;

    /**
     * 字节偏移量
     */
    private Integer paraOffset;

    /**
     * 掩码
     */
    private String paraMask;

    /**
     * 处理描述
     */
    private String procDesc;

    /**
     * 处理方法（放在procDesc之后等待其先初始化）
     */
    private ProcIdTypeEnum procId;


    /**
     * 单位
     */
    private String paraUnit;

    /**
     * 最小值
     */
    private Double minValue;

    /**
     * 最大值
     */
    private Double maxValue;

    /**
     * 遥测包id，对应b_package表id
     */
    private String pkgId;

    public static IntgParam transEntity(BParam param) {
        IntgParam entity = new IntgParam();
        entity.setId(param.getId().toString());
        entity.setParaCode(param.getParaCode());
        entity.setParaName(param.getParaName());
        entity.setParaLen(param.getParaLen());
        entity.setParaOffset(param.getParaOffset());
        entity.setParaUnit(param.getParaUnit());
        entity.setParaMask(param.getParaMask());
        entity.setProcDesc(param.getProcDesc());
        entity.setMinValue(param.getMinValue());
        entity.setMaxValue(param.getMaxValue());
        entity.setPkgId(param.getPkgId().toString());
        entity.setProcId(param.getProcId());
        entity.setSysCode(param.getSysCode());
        return entity;
    }

}
