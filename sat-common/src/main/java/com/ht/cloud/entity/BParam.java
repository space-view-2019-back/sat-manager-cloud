package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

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
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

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
     * 参数所属卫星id
     */
    private Long satelliteId;
    
    /**
     * 健康状态判读时是否与上一圈比较
     */
    private Boolean isCompareWithPrevious;
    /**
     * 参数所属卫星
     */
    @TableField(exist = false)
    private String satelliteName;
    /**
     * 是否订阅参数报警
     */
    @TableField(exist = false)
    private Boolean isParamErrorAlarm;
    /**
     * 是否订阅规则变更
     */
    @TableField(exist = false)
    private Boolean isParamRuleReminder;
    /**
     * 参数错误计数
     */
    @TableField(exist = false)
    private Integer errorCount;
    /**
     * 参数范围
     */
    @TableField(exist = false)
    private String paramRuleDesc;

    /**
     * 参数判读规则集合
     */
    @TableField(exist = false)
    private List<BParamRule> paramRules;

    /**
     * 参数包名
     */
    @TableField(exist = false)
    private String packageName;

    /**
     * 是否已被用户订阅
     */
    @TableField(exist = false)
    private Boolean isSubscribed;
}
