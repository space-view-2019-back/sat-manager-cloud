package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-13
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("b_param")
public class PGOldBParam implements Serializable {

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


}
