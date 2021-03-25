package com.ht.cloud.entity;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BParam implements Serializable, Cloneable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-UUID
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 参数代号
     */
    private String paraCode;

    /**
     * 参数名
     */
    private String paraName;

    /**
     * 工程值类型(1-无符号整型 2-有符号整型 3-浮点 4-双精度)
     */
    private Integer paraValueType;

    /**
     * 源码值类型(65-浮点 66-双精度 68-无符号整型 69-有符号整型)
     */
    private Integer rawValueType;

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
     * 处理方法(67-补码 68-双精度 69-曲线 70-浮点 77-描述 82-直读 84-温度 87-外挂处理 88-补码曲线)
     */
    private Integer procId;

    /**
     * 处理描述
     */
    private String procDesc;

    /**
     * 更新周期(毫秒值)
     */
    private Integer updateTime;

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
     * 异常监控类型 1-门限类 2-状态类(DESC中存储的为正常值) 3-状态类(DESC中存储的为异常值) 4-随时间变化类(DESC中存储的为正常变化类型)
     */
    private Integer watcherType;

    /**
     * 异常值描述
     */
    private String watcherDesc;

    /**
     * 参数所属卫星id
     */
    private Integer satelliteId;

    /*========================以下为自定义参数========================*/
    /**
     * 是否延遥
     */
    @TableField(exist = false)
    private Boolean isDelay;

    /**
     * 分包遥测类型： XS-10包 ZB-14包
     */
    @TableField(exist = false)
    private String paraCodeType;

    /**
     * 源码值未处理前原值
     */
    @TableField(exist = false)
    private String rawValueHex;

    /**
     * 源码值
     */
    @TableField(exist = false)
    private String rawValue;

    /**
     * 源码值解析出的工程值
     */
    @TableField(exist = false)
    private String paraValue;

    /**
     * 源码值解析出的工程值（带符号）
     */
    @TableField(exist = false)
    private String paraValueWithUnit;

    /**
     * 数据更新时间
     */
    @TableField(exist = false)
    private LocalDateTime dataUpdateTime;

    /**
     * 星上时间
     */
    @TableField(exist = false)
    private LocalDateTime satelliteTime;

    /**
     * 遥测包内参数表中参数值是否超出范围
     */
    @TableField(exist = false)
    private Boolean isExceedThreshold;

    /**
     * 1-超出门限 2-状态类异常 3-随时间变化异常
     */
    @TableField(exist = false)
    private Integer errorFlag;

    /**
     * 同一参数上一次的工程值
     */
    @TableField(exist = false)
    private String previousParaValue;

    /**
     * 参数监控设置
     */
    @TableField(exist = false)
    private List<BParamJudge> paramJudgeList;

    @Override
    public Object clone() throws CloneNotSupportedException {
        return super.clone();
    }
}
